package com.cafe.payments;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "payments")
@Getter
@Setter
public class Payment {
    @Id
    @GeneratedValue
    private UUID id;
    private UUID orderId;
    private UUID userId;
    private UUID cashSessionId;
    private BigDecimal amount;
    @Enumerated(EnumType.STRING)
    private PaymentMethod paymentMethod;
    private String status = "VALIDATED";
    private String idempotencyKey;
    private Instant paidAt;
    private String cancelReason;
    private UUID cancelledBy;
    private Instant cancelledAt;

    public boolean isCancelled() {
        return "CANCELLED".equals(status);
    }
}
