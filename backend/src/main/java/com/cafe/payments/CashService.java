package com.cafe.payments;

import com.cafe.audit.AuditService;
import com.cafe.common.ApiException;
import com.cafe.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class CashService {
    private final CashSessionRepository sessions;
    private final PaymentRepository payments;
    private final List<CashMovement> movements;
    private final CurrentUser currentUser;
    private final AuditService audit;
    private final ApplicationEventPublisher events;
    private final JdbcTemplate jdbc;
    private final Clock clock;

    public record CashClosed(UUID sessionId, BigDecimal difference) {
    }

    public CashSession open(BigDecimal openingAmount) {
        if (sessions.findByClosedAtIsNull().isPresent()) {
            throw ApiException.conflict("Une caisse est déjà ouverte");
        }
        CashSession session = new CashSession();
        session.setRegisterId(jdbc.queryForObject("select id from cash_registers order by name limit 1", UUID.class));
        session.setOpenedBy(currentUser.id());
        session.setOpenedAt(clock.instant());
        session.setOpeningAmount(openingAmount);
        sessions.saveAndFlush(session);
        audit.log("CASH_OPEN", openingAmount.toPlainString());
        return session;
    }

    public CashSession close(BigDecimal counted) {
        CashSession session = sessions.lockOpen()
                .orElseThrow(() -> ApiException.conflict("Aucune caisse ouverte"));
        BigDecimal expected = expected(session);
        session.setClosedBy(currentUser.id());
        session.setClosedAt(clock.instant());
        session.setCountedAmount(counted);
        session.setExpectedAmount(expected);
        session.setDifference(counted.subtract(expected));
        audit.log("CASH_CLOSE", "écart " + session.getDifference().toPlainString());
        events.publishEvent(new CashClosed(session.getId(), session.getDifference()));
        return session;
    }

    /** Seule la dernière caisse clôturée peut être rouverte, tant qu'aucune autre n'est ouverte. */
    public void reopen(UUID sessionId, String reason) {
        if (sessions.findByClosedAtIsNull().isPresent()) {
            throw ApiException.conflict("Une caisse est déjà ouverte");
        }
        CashSession session = sessions.findTop60ByOrderByOpenedAtDesc().stream().findFirst()
                .filter(s -> s.getId().equals(sessionId))
                .orElseThrow(() -> ApiException.conflict("Seule la dernière caisse peut être rouverte"));
        // L'ancienne clôture reste lisible dans le journal.
        audit.log("CASH_REOPEN", "compté " + session.getCountedAmount() + ", écart " + session.getDifference()
                + " : " + reason);
        session.setClosedAt(null);
        session.setClosedBy(null);
        session.setCountedAmount(null);
        session.setExpectedAmount(null);
        session.setDifference(null);
    }

    public BigDecimal expected(CashSession session) {
        BigDecimal out = movements.stream().map(m -> m.cashOut(session.getId()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return session.getOpeningAmount().add(payments.cashTotal(session.getId())).subtract(out);
    }
}
