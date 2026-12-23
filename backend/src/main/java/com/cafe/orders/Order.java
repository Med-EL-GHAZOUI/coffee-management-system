package com.cafe.orders;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.Generated;
import org.springframework.data.domain.Persistable;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** L'identifiant peut venir de l'appareil (hors ligne), d'où {@link Persistable}. */
@Entity
@Table(name = "orders")
@Getter
@Setter
public class Order implements Persistable<UUID> {
    @Id
    private UUID id;
    @Generated
    @Column(insertable = false, updatable = false)
    private Long orderNumber;
    private UUID tableId;
    private UUID userId;
    @Enumerated(EnumType.STRING)
    private OrderType orderType;
    @Enumerated(EnumType.STRING)
    private OrderStatus status = OrderStatus.PENDING;
    @Enumerated(EnumType.STRING)
    private PaymentStatus paymentStatus = PaymentStatus.UNPAID;
    private String customerName;
    private String note;
    private BigDecimal subtotalAmount = BigDecimal.ZERO;
    private BigDecimal discountAmount = BigDecimal.ZERO;
    private BigDecimal totalAmount = BigDecimal.ZERO;
    private BigDecimal paidAmount = BigDecimal.ZERO;
    private String cancelReason;
    private Instant createdAt = Instant.now();
    private Instant updatedAt = Instant.now();
    @Version
    private Long version;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderItem> items = new ArrayList<>();

    @Override
    public boolean isNew() {
        return version == null;
    }

    public BigDecimal remaining() {
        return totalAmount.subtract(paidAmount);
    }

    public void add(OrderItem item) {
        item.setOrder(this);
        items.add(item);
    }

    public void recalculate() {
        subtotalAmount = items.stream().map(OrderItem::getSubtotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        totalAmount = subtotalAmount.subtract(discountAmount).max(BigDecimal.ZERO);
        updatedAt = Instant.now();
    }
}
