package com.cafe.payments;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "cash_sessions")
@Getter
@Setter
public class CashSession {
    @Id
    @GeneratedValue
    private UUID id;
    private UUID registerId;
    private UUID openedBy;
    private Instant openedAt;
    private BigDecimal openingAmount;
    private UUID closedBy;
    private Instant closedAt;
    private BigDecimal countedAmount;
    private BigDecimal expectedAmount;
    private BigDecimal difference;
}
