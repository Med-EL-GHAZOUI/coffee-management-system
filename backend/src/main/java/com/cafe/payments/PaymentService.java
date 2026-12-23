package com.cafe.payments;

import com.cafe.audit.AuditService;
import com.cafe.common.ApiException;
import com.cafe.orders.*;
import com.cafe.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PaymentService {
    private final PaymentRepository payments;
    private final CashSessionRepository sessions;
    private final OrderService orders;
    private final CurrentUser currentUser;
    private final AuditService audit;
    private final Clock clock;

    @Transactional
    public Payment pay(UUID orderId, BigDecimal amount, PaymentMethod method, String key) {
        // Le verrou de la commande est pris avant la lecture de la clé : deux renvois simultanés se suivent.
        Order order = orders.locked(orderId);
        Payment existing = payments.findByIdempotencyKey(key).orElse(null);
        if (existing != null) {
            if (!existing.getOrderId().equals(orderId) || existing.getAmount().compareTo(amount) != 0) {
                throw ApiException.conflict("Clé d'idempotence déjà utilisée pour un autre paiement");
            }
            return existing;
        }
        if (order.getStatus() == OrderStatus.CANCELLED || order.getPaymentStatus() == PaymentStatus.PAID) {
            throw ApiException.conflict("Commande déjà payée ou annulée");
        }
        if (amount.compareTo(order.remaining()) > 0) {
            throw ApiException.badRequest("Montant supérieur au reste à payer : " + order.remaining());
        }
        CashSession session = sessions.lockOpen().orElse(null);
        if (method == PaymentMethod.CASH && session == null) {
            throw ApiException.conflict("Ouvrez la caisse avant d'encaisser des espèces");
        }
        Payment payment = new Payment();
        payment.setOrderId(orderId);
        payment.setUserId(currentUser.id());
        payment.setCashSessionId(session == null ? null : session.getId());
        payment.setAmount(amount);
        payment.setPaymentMethod(method);
        payment.setIdempotencyKey(key);
        payment.setPaidAt(clock.instant());
        payments.save(payment);

        order.setPaidAmount(order.getPaidAmount().add(amount));
        orders.settle(order);
        audit.log("PAYMENT", "#" + order.getOrderNumber() + " " + amount + " " + method);
        return payment;
    }
}
