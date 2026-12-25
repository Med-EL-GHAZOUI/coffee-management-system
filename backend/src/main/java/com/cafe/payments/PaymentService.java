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

    /** Correction : le paiement reste en base, marqué annulé, et la commande redevient à encaisser. */
    @Transactional
    public void cancel(UUID paymentId, String reason) {
        UUID orderId = payments.orderIdOf(paymentId).orElseThrow(() -> ApiException.notFound("Paiement"));
        Order order = orders.locked(orderId);
        Payment payment = payments.findById(paymentId).orElseThrow();
        if (payment.isCancelled()) {
            throw ApiException.conflict("Paiement déjà annulé");
        }
        if (payment.getPaymentMethod() == PaymentMethod.CASH && !sessions.lockOpen()
                .map(s -> s.getId().equals(payment.getCashSessionId())).orElse(false)) {
            throw ApiException.conflict("La caisse de ce paiement est clôturée : rouvrez-la d'abord");
        }
        payment.setStatus("CANCELLED");
        payment.setCancelReason(reason);
        payment.setCancelledBy(currentUser.id());
        payment.setCancelledAt(clock.instant());
        order.setPaidAmount(order.getPaidAmount().subtract(payment.getAmount()));
        orders.unsettle(order);
        audit.log("PAYMENT_CANCEL", "#" + order.getOrderNumber() + " " + payment.getAmount() + " " + reason);
    }
}
