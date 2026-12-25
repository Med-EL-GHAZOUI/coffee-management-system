package com.cafe.orders;

import com.cafe.audit.AuditService;
import com.cafe.catalog.*;
import com.cafe.common.ApiException;
import com.cafe.orders.OrderDtos.*;
import com.cafe.security.CurrentUser;
import com.cafe.tables.CafeTable;
import com.cafe.tables.CafeTableRepository;
import com.cafe.tables.TableStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.*;

@Service
@RequiredArgsConstructor
@Transactional
public class OrderService {
    public static final List<OrderStatus> OPEN =
            Arrays.stream(OrderStatus.values()).filter(OrderStatus::isOpen).toList();

    private final OrderRepository orders;
    private final ProductRepository products;
    private final SupplementRepository supplements;
    private final CafeTableRepository tables;
    private final CurrentUser currentUser;
    private final AuditService audit;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public OrderDto create(CreateOrder request) {
        if (request.id() != null) {
            Optional<Order> existing = orders.findById(request.id());
            if (existing.isPresent()) {
                return OrderDto.from(existing.get());
            }
        }
        Order order = new Order();
        order.setId(request.id() != null ? request.id() : UUID.randomUUID());
        order.setOrderType(request.orderType());
        order.setCustomerName(request.customerName());
        order.setNote(request.note());
        order.setUserId(currentUser.id());
        if (request.orderType() == OrderType.DINE_IN) {
            if (request.tableId() == null) {
                throw ApiException.badRequest("Une commande sur place exige une table");
            }
            occupy(request.tableId());
            order.setTableId(request.tableId());
        }
        request.items().forEach(i -> order.add(item(i)));
        order.recalculate();
        Order saved = orders.saveAndFlush(order);
        publish(OrderEvent.Kind.CREATED, saved);
        return OrderDto.from(saved);
    }

    public OrderDto addItems(UUID id, AddItems request) {
        Order order = unpaid(id);
        request.items().forEach(i -> order.add(item(i)));
        return changed(order);
    }

    public OrderDto removeItem(UUID id, UUID itemId) {
        Order order = unpaid(id);
        if (order.getStatus() != OrderStatus.PENDING && !currentUser.has("ORDER_CANCEL")) {
            throw ApiException.forbidden("Préparation commencée : autorisation d'annulation requise");
        }
        if (order.getItems().size() == 1) {
            throw ApiException.badRequest("Dernier article : annulez la commande");
        }
        OrderItem item = order.getItems().stream().filter(i -> i.getId().equals(itemId)).findFirst()
                .orElseThrow(() -> ApiException.notFound("Article"));
        order.getItems().remove(item);
        audit.log("ORDER_ITEM_REMOVE", "#" + order.getOrderNumber() + " " + item.getProductName());
        return changed(order);
    }

    public OrderDto discount(UUID id, BigDecimal amount) {
        Order order = unpaid(id);
        if (amount.compareTo(order.getSubtotalAmount()) > 0) {
            throw ApiException.badRequest("La remise dépasse le montant");
        }
        order.setDiscountAmount(amount);
        audit.log("ORDER_DISCOUNT", "#" + order.getOrderNumber() + " -" + amount);
        return changed(order);
    }

    public OrderDto changeStatus(UUID id, OrderStatus next) {
        Order order = locked(id);
        if (!order.getStatus().canMoveTo(next)) {
            throw ApiException.conflict("Passage " + order.getStatus() + " -> " + next + " impossible");
        }
        if (next == OrderStatus.COMPLETED && order.getPaymentStatus() != PaymentStatus.PAID) {
            throw ApiException.conflict("Commande non payée");
        }
        order.setStatus(next);
        completeIfSettled(order);
        if (next == OrderStatus.SERVED && order.getPaymentStatus() != PaymentStatus.PAID) {
            publish(OrderEvent.Kind.TO_CASH, order);
        }
        return changed(order);
    }

    public OrderDto cancel(UUID id, String reason) {
        Order order = locked(id);
        if (!order.getStatus().isOpen()) {
            throw ApiException.conflict("Commande déjà clôturée");
        }
        if (order.getPaidAmount().signum() > 0) {
            throw ApiException.conflict("Des paiements existent : annulation impossible");
        }
        order.setStatus(OrderStatus.CANCELLED);
        order.setCancelReason(reason);
        freeIfUnused(order.getTableId());
        audit.log("ORDER_CANCEL", "#" + order.getOrderNumber() + " " + reason);
        order.setUpdatedAt(clock.instant());
        publish(OrderEvent.Kind.CANCELLED, order);
        return OrderDto.from(order);
    }

    public OrderDto transfer(UUID id, UUID tableId) {
        Order order = unpaid(id);
        UUID previous = order.getTableId();
        if (tableId.equals(previous)) {
            return OrderDto.from(order);
        }
        occupy(tableId);
        order.setTableId(tableId);
        order.setOrderType(OrderType.DINE_IN);
        freeIfUnused(previous);
        return changed(order);
    }

    /** Déplace les articles de la commande source vers la cible, puis annule la source. */
    public OrderDto merge(UUID targetId, UUID sourceId) {
        if (targetId.equals(sourceId)) {
            throw ApiException.badRequest("Impossible de fusionner une commande avec elle-même");
        }
        // Verrous toujours pris dans le même ordre pour éviter un interblocage.
        boolean targetFirst = targetId.compareTo(sourceId) < 0;
        Order first = unpaid(targetFirst ? targetId : sourceId);
        Order second = unpaid(targetFirst ? sourceId : targetId);
        Order target = targetFirst ? first : second;
        Order source = targetFirst ? second : first;
        if (source.getPaidAmount().signum() > 0) {
            throw ApiException.conflict("La commande source a déjà des paiements");
        }
        for (OrderItem item : source.getItems()) {
            OrderItem copy = new OrderItem();
            copy.setProductId(item.getProductId());
            copy.setVariantId(item.getVariantId());
            copy.setProductName(item.getProductName());
            copy.setQuantity(item.getQuantity());
            copy.setUnitPrice(item.getUnitPrice());
            copy.setSubtotal(item.getSubtotal());
            copy.setSupplements(item.getSupplements());
            copy.setNote(item.getNote());
            target.add(copy);
        }
        target.setDiscountAmount(target.getDiscountAmount().add(source.getDiscountAmount()));
        source.setStatus(OrderStatus.CANCELLED);
        source.setCancelReason("Fusionnée avec #" + target.getOrderNumber());
        freeIfUnused(source.getTableId());
        audit.log("ORDER_MERGE", "#" + source.getOrderNumber() + " -> #" + target.getOrderNumber());
        publish(OrderEvent.Kind.CANCELLED, source);
        return changed(target);
    }

    /** Appelé par le module paiements après mise à jour de {@code paidAmount}. */
    public void settle(Order order) {
        boolean paid = order.remaining().signum() <= 0;
        order.setPaymentStatus(paid ? PaymentStatus.PAID : PaymentStatus.PARTIAL);
        order.setUpdatedAt(clock.instant());
        if (paid) {
            // La table reste occupée jusqu'à la validation du serveur (TableController#clear).
            completeIfSettled(order);
            publish(OrderEvent.Kind.PAID, order);
            if (order.getTableId() != null) {
                publish(OrderEvent.Kind.TABLE_TO_CLEAR, order);
            }
        } else {
            publish(OrderEvent.Kind.UPDATED, order);
        }
    }

    /** Appelé après l'annulation d'un paiement : la commande redevient à encaisser. */
    public void unsettle(Order order) {
        order.setPaymentStatus(order.getPaidAmount().signum() > 0 ? PaymentStatus.PARTIAL : PaymentStatus.UNPAID);
        if (order.getStatus() == OrderStatus.COMPLETED) {
            order.setStatus(OrderStatus.SERVED);
        }
        if (order.getTableId() != null) {
            occupy(order.getTableId());
        }
        order.setUpdatedAt(clock.instant());
        publish(OrderEvent.Kind.UPDATED, order);
    }

    public Order locked(UUID id) {
        return orders.lock(id).orElseThrow(() -> ApiException.notFound("Commande"));
    }

    private Order unpaid(UUID id) {
        Order order = locked(id);
        if (!order.getStatus().isOpen() || order.getPaymentStatus() == PaymentStatus.PAID) {
            throw ApiException.conflict("Commande déjà payée ou clôturée");
        }
        return order;
    }

    private void completeIfSettled(Order order) {
        if (order.getStatus() == OrderStatus.SERVED && order.getPaymentStatus() == PaymentStatus.PAID) {
            order.setStatus(OrderStatus.COMPLETED);
        }
    }

    private OrderDto changed(Order order) {
        order.recalculate();
        if (order.getTotalAmount().compareTo(order.getPaidAmount()) < 0) {
            throw ApiException.conflict("Le total deviendrait inférieur au montant déjà payé");
        }
        orders.saveAndFlush(order);
        publish(OrderEvent.Kind.UPDATED, order);
        return OrderDto.from(order);
    }

    private void occupy(UUID tableId) {
        CafeTable table = tables.lock(tableId).orElseThrow(() -> ApiException.notFound("Table"));
        table.setStatus(TableStatus.OCCUPIED);
    }

    private void freeIfUnused(UUID tableId) {
        if (tableId == null) {
            return;
        }
        orders.flush();
        if (orders.countByTableIdAndStatusInAndPaymentStatusNot(tableId, OPEN, PaymentStatus.PAID) == 0) {
            tables.lock(tableId).ifPresent(t -> t.setStatus(TableStatus.AVAILABLE));
        }
    }

    /** Le prix est toujours calculé par le serveur, jamais reçu du client. */
    private OrderItem item(ItemRequest request) {
        Product product = products.findById(request.productId())
                .filter(p -> !p.isArchived() && p.isAvailable())
                .orElseThrow(() -> ApiException.badRequest("Produit indisponible"));
        BigDecimal price = product.priceOn(LocalDate.now(clock));
        String name = product.getName();
        if (request.variantId() != null) {
            ProductVariant variant = product.getVariants().stream()
                    .filter(v -> v.isActive() && v.getId().equals(request.variantId()))
                    .findFirst().orElseThrow(() -> ApiException.badRequest("Variante inconnue"));
            price = price.add(variant.getPriceDelta());
            name += " (" + variant.getName() + ")";
        }
        List<String> extras = new ArrayList<>();
        for (UUID supplementId : request.supplementIds() == null ? List.<UUID>of() : request.supplementIds()) {
            Supplement supplement = supplements.findById(supplementId).filter(Supplement::isActive)
                    .orElseThrow(() -> ApiException.badRequest("Supplément indisponible"));
            price = price.add(supplement.getPrice());
            extras.add(supplement.getName());
        }
        OrderItem item = new OrderItem();
        item.setProductId(product.getId());
        item.setVariantId(request.variantId());
        item.setProductName(name);
        item.setQuantity(request.quantity());
        item.setUnitPrice(price);
        item.setSubtotal(price.multiply(BigDecimal.valueOf(request.quantity())));
        item.setSupplements(extras.isEmpty() ? null : String.join(", ", extras));
        item.setNote(request.note());
        return item;
    }

    private void publish(OrderEvent.Kind kind, Order order) {
        events.publishEvent(new OrderEvent(kind, order.getId(), order.getOrderNumber(), order.getStatus()));
    }
}
