package com.cafe.payments;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PaymentRepository extends JpaRepository<Payment, UUID> {
    Optional<Payment> findByIdempotencyKey(String key);

    List<Payment> findByOrderIdOrderByPaidAt(UUID orderId);

    List<Payment> findByPaidAtGreaterThanEqualAndPaidAtLessThanOrderByPaidAt(Instant from, Instant to);

    @Query("select coalesce(sum(p.amount), 0) from Payment p where p.cashSessionId = :sessionId "
            + "and p.paymentMethod = com.cafe.payments.PaymentMethod.CASH")
    BigDecimal cashTotal(UUID sessionId);
}
