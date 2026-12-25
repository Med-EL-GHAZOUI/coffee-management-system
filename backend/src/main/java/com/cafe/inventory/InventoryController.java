package com.cafe.inventory;

import com.cafe.common.ApiException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.*;

@RestController
@RequestMapping("/api/inventory")
@PreAuthorize("hasAnyAuthority('STOCK_MANAGE','REPORT_VIEW')")
@RequiredArgsConstructor
public class InventoryController {
    private static final String MANAGE = "hasAuthority('STOCK_MANAGE')";

    private final JdbcTemplate jdbc;
    private final StockService stock;

    public record IngredientRequest(@NotBlank String name, @NotBlank String unit,
                                    @NotNull @PositiveOrZero BigDecimal minimumQuantity) {
    }

    public record MovementRequest(@NotNull MovementType type, @NotNull BigDecimal quantity, String reason) {
    }

    public record RecipeLine(@NotNull UUID ingredientId, @NotNull @Positive BigDecimal quantity) {
    }

    public record RecipeRequest(UUID variantId, @NotNull List<@Valid RecipeLine> items) {
    }

    @GetMapping("/ingredients")
    List<Map<String, Object>> ingredients() {
        return jdbc.queryForList("select id, name, unit, current_quantity as \"currentQuantity\", "
                + "minimum_quantity as \"minimumQuantity\", current_quantity <= minimum_quantity as low "
                + "from ingredients order by name");
    }

    @PostMapping("/ingredients")
    @PreAuthorize(MANAGE)
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, UUID> create(@Valid @RequestBody IngredientRequest r) {
        UUID id = jdbc.queryForObject(
                "insert into ingredients(name, unit, minimum_quantity) values (?,?,?) returning id",
                UUID.class, r.name().trim(), r.unit(), r.minimumQuantity());
        return Map.of("id", id);
    }

    @PutMapping("/ingredients/{id}")
    @PreAuthorize(MANAGE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void update(@PathVariable UUID id, @Valid @RequestBody IngredientRequest r) {
        if (jdbc.update("update ingredients set name = ?, unit = ?, minimum_quantity = ? where id = ?",
                r.name().trim(), r.unit(), r.minimumQuantity(), id) == 0) {
            throw ApiException.notFound("Ingrédient");
        }
    }

    /** IN / OUT : quantité positive. ADJUSTMENT : quantité réellement comptée. */
    @PostMapping("/ingredients/{id}/movements")
    @PreAuthorize(MANAGE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void move(@PathVariable UUID id, @Valid @RequestBody MovementRequest r) {
        if (r.type() == MovementType.ADJUSTMENT) {
            if (r.quantity().signum() < 0) {
                throw ApiException.badRequest("Quantité comptée négative");
            }
            stock.count(id, r.quantity(), r.reason());
            return;
        }
        if (r.type() != MovementType.IN && r.type() != MovementType.OUT) {
            throw ApiException.badRequest("Type réservé au système");
        }
        if (r.quantity().signum() <= 0) {
            throw ApiException.badRequest("La quantité doit être positive");
        }
        stock.move(id, r.type() == MovementType.IN ? r.quantity() : r.quantity().negate(), r.type(),
                r.reason(), null);
    }

    @GetMapping("/movements")
    List<Map<String, Object>> movements(@RequestParam(required = false) UUID ingredientId) {
        String sql = "select m.id, m.ingredient_id as \"ingredientId\", i.name, i.unit, m.movement_type as type, "
                + "m.quantity, m.reason, case when u.username = 'superadmin' then '—' else u.full_name end as \"user\", m.created_at as \"createdAt\" "
                + "from stock_movements m join ingredients i on i.id = m.ingredient_id "
                + "left join users u on u.id = m.user_id ";
        return ingredientId == null
                ? jdbc.queryForList(sql + "order by m.created_at desc limit 200")
                : jdbc.queryForList(sql + "where m.ingredient_id = ? order by m.created_at desc limit 200",
                        ingredientId);
    }

    @GetMapping("/recipes/{productId}")
    List<Map<String, Object>> recipe(@PathVariable UUID productId) {
        return jdbc.queryForList("select r.variant_id as \"variantId\", i.ingredient_id as \"ingredientId\", "
                + "g.name, g.unit, i.quantity from recipes r join recipe_items i on i.recipe_id = r.id "
                + "join ingredients g on g.id = i.ingredient_id where r.product_id = ?", productId);
    }

    /** Remplace la recette ; une liste vide la supprime. */
    @PutMapping("/recipes/{productId}")
    @PreAuthorize(MANAGE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void saveRecipe(@PathVariable UUID productId, @Valid @RequestBody RecipeRequest r) {
        if (r.variantId() != null && jdbc.queryForObject(
                "select count(*) from product_variants where id = ? and product_id = ?",
                Integer.class, r.variantId(), productId) == 0) {
            throw ApiException.badRequest("Variante inconnue");
        }
        jdbc.update("delete from recipes where product_id = ? and variant_id is not distinct from ?",
                productId, r.variantId());
        if (r.items().isEmpty()) {
            return;
        }
        UUID recipe = jdbc.queryForObject("insert into recipes(product_id, variant_id) values (?,?) returning id",
                UUID.class, productId, r.variantId());
        r.items().forEach(line -> jdbc.update(
                "insert into recipe_items(recipe_id, ingredient_id, quantity) values (?,?,?)",
                recipe, line.ingredientId(), line.quantity()));
    }
}
