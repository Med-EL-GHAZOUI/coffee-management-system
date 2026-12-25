package com.cafe.notifications;

import com.cafe.inventory.LowStockEvent;
import com.cafe.orders.OrderEvent;
import com.cafe.payments.CashService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.Map;

/**
 * La notification est enregistrée dans la transaction métier ; la diffusion WebSocket n'a lieu
 * qu'après validation, pour ne jamais annoncer une opération annulée.
 */
@Service
@RequiredArgsConstructor
public class NotificationService {
    private final JdbcTemplate jdbc;
    private final SimpMessagingTemplate messaging;
    private final ApplicationEventPublisher events;

    public record Created(String type, String message, String permission) {
    }

    @EventListener
    public void onOrder(OrderEvent event) {
        switch (event.kind()) {
            case CREATED -> save("NEW_ORDER", "Nouvelle commande #" + event.orderNumber(), "ORDER_PREPARE");
            case TO_CASH -> save("ORDER_TO_CASH", "Commande #" + event.orderNumber() + " servie : à encaisser",
                    "PAYMENT_PROCESS");
            case TABLE_TO_CLEAR -> save("TABLE_TO_CLEAR",
                    "Commande #" + event.orderNumber() + " payée : libérez la table quand elle est vide",
                    "ORDER_CREATE");
            default -> {
            }
        }
    }

    @EventListener
    public void onLowStock(LowStockEvent event) {
        save("LOW_STOCK", "Stock faible : " + event.name() + " (" + event.quantity().stripTrailingZeros()
                .toPlainString() + " " + event.unit() + ")", "STOCK_MANAGE");
    }

    @EventListener
    public void onCashClosed(CashService.CashClosed event) {
        save("CASH_CLOSED", "Caisse fermée, écart : " + event.difference().toPlainString() + " MAD", "REPORT_VIEW");
    }

    @TransactionalEventListener
    public void push(Created n) {
        messaging.convertAndSend("/topic/notifications." + n.permission(),
                Map.of("type", n.type(), "message", n.message()));
    }

    /** Signal de rafraîchissement : les clients rechargent la commande par l'API. */
    @TransactionalEventListener
    public void pushOrder(OrderEvent event) {
        messaging.convertAndSend("/topic/orders", event);
    }

    private void save(String type, String message, String permission) {
        jdbc.update("insert into notifications(type, message, permission) values (?,?,?)", type, message, permission);
        events.publishEvent(new Created(type, message, permission));
    }
}
