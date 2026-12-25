package com.cafe.expenses;

import com.cafe.payments.CashMovement;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.UUID;

/** Hors du contrôleur protégé : un caissier sans EXPENSE_MANAGE doit pouvoir clôturer sa caisse. */
@Component
@RequiredArgsConstructor
class ExpenseCashMovement implements CashMovement {
    private final JdbcTemplate jdbc;

    @Override
    public BigDecimal cashOut(UUID sessionId) {
        return jdbc.queryForObject("select coalesce(sum(amount), 0) from expenses where cash_session_id = ?",
                BigDecimal.class, sessionId);
    }
}
