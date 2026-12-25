package com.cafe.orders;

public enum OrderStatus {
    PENDING, PREPARING, READY, SERVED, COMPLETED, CANCELLED;

    public boolean isOpen() {
        return this != COMPLETED && this != CANCELLED;
    }

    /** Le cycle avance d'une étape à la fois ; l'annulation a son propre point d'entrée. */
    public boolean canMoveTo(OrderStatus next) {
        return next != CANCELLED && isOpen() && next.ordinal() == ordinal() + 1;
    }
}
