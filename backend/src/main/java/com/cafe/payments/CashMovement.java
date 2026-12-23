package com.cafe.payments;

import java.math.BigDecimal;
import java.util.UUID;

/** Sorties d'espèces d'une session, fournies par d'autres modules (dépenses). */
public interface CashMovement {
    BigDecimal cashOut(UUID sessionId);
}
