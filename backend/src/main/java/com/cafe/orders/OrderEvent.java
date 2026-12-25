package com.cafe.orders;

import java.util.UUID;

/** Publié dans la transaction : les autres modules (stock, notifications) s'y abonnent. */
public record OrderEvent(Kind kind, UUID orderId, Long orderNumber, OrderStatus status) {
    public enum Kind {
        CREATED, UPDATED, PAID, CANCELLED, TO_CASH, TABLE_TO_CLEAR
    }
}
