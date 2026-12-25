package com.cafe.inventory;

import com.cafe.common.ApiException;
import com.cafe.orders.Order;
import com.cafe.orders.OrderEvent;
import com.cafe.orders.OrderItem;
import com.cafe.orders.OrderRepository;
import com.cafe.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

@Service
@RequiredArgsConstructor
@Transactional
public class StockService {
    private final JdbcTemplate jdbc;
    private final OrderRepository orders;
    private final CurrentUser currentUser;
    private final ApplicationEventPublisher events;

    private record Level(String name, String unit, BigDecimal quantity, BigDecimal minimum) {
    }

    /**
     * Applique un mouvement signé. La mise à jour est atomique côté base (pas de lecture puis écriture).
     * Le stock peut devenir négatif : une vente déjà encaissée n'est pas bloquée, l'alerte signale l'écart.
     */
    public void move(UUID ingredientId, BigDecimal delta, MovementType type, String reason, UUID orderId) {
        List<Level> levels = jdbc.query(
                "update ingredients set current_quantity = current_quantity + ? where id = ? "
                        + "returning name, unit, current_quantity, minimum_quantity",
                (rs, i) -> new Level(rs.getString(1), rs.getString(2), rs.getBigDecimal(3), rs.getBigDecimal(4)),
                delta, ingredientId);
        if (levels.isEmpty()) {
            throw ApiException.notFound("Ingrédient");
        }
        UUID userId = currentUser.optional().map(u -> u.getId()).orElse(null);
        jdbc.update("insert into stock_movements(ingredient_id, user_id, order_id, movement_type, quantity, reason) "
                + "values (?,?,?,?,?,?)", ingredientId, userId, orderId, type.name(), delta, reason);
        Level level = levels.get(0);
        BigDecimal before = level.quantity().subtract(delta);
        // Alerte uniquement au franchissement du seuil.
        if (level.quantity().compareTo(level.minimum()) <= 0 && before.compareTo(level.minimum()) > 0) {
            events.publishEvent(new LowStockEvent(ingredientId, level.name(), level.quantity(), level.unit()));
        }
    }

    /** Inventaire : fixe la quantité comptée et trace la différence. */
    public void count(UUID ingredientId, BigDecimal counted, String reason) {
        List<BigDecimal> current = jdbc.queryForList(
                "select current_quantity from ingredients where id = ? for update", BigDecimal.class, ingredientId);
        if (current.isEmpty()) {
            throw ApiException.notFound("Ingrédient");
        }
        move(ingredientId, counted.subtract(current.get(0)), MovementType.ADJUSTMENT, reason, null);
    }

    /** Une vente payée consomme les ingrédients de chaque recette, dans la même transaction. */
    @EventListener
    public void onOrder(OrderEvent event) {
        if (event.kind() != OrderEvent.Kind.PAID) {
            return;
        }
        // Une commande réencaissée après correction ne consomme pas le stock une seconde fois.
        if (Boolean.TRUE.equals(jdbc.queryForObject("select exists(select 1 from stock_movements "
                + "where order_id = ? and movement_type = 'SALE')", Boolean.class, event.orderId()))) {
            return;
        }
        Order order = orders.findById(event.orderId()).orElseThrow();
        // Trié par identifiant : deux ventes simultanées verrouillent les lignes dans le même ordre.
        Map<UUID, BigDecimal> consumption = new TreeMap<>();
        for (OrderItem item : order.getItems()) {
            for (Map<String, Object> line : recipe(item.getProductId(), item.getVariantId())) {
                consumption.merge((UUID) line.get("ingredient_id"),
                        ((BigDecimal) line.get("quantity")).multiply(BigDecimal.valueOf(item.getQuantity())),
                        BigDecimal::add);
            }
        }
        consumption.forEach((ingredient, quantity) -> move(ingredient, quantity.negate(), MovementType.SALE,
                "Vente #" + order.getOrderNumber(), order.getId()));
    }

    /** La recette de la variante l'emporte sur celle du produit. */
    private List<Map<String, Object>> recipe(UUID productId, UUID variantId) {
        String lines = "select i.ingredient_id, i.quantity from recipes r join recipe_items i on i.recipe_id = r.id ";
        if (variantId != null) {
            var specific = jdbc.queryForList(lines + "where r.variant_id = ?", variantId);
            if (!specific.isEmpty()) {
                return specific;
            }
        }
        return jdbc.queryForList(lines + "where r.product_id = ? and r.variant_id is null", productId);
    }
}
