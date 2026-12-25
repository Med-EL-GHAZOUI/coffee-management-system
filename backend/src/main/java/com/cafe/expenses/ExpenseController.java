package com.cafe.expenses;

import com.cafe.audit.AuditService;
import com.cafe.common.ApiException;
import com.cafe.payments.CashSession;
import com.cafe.payments.CashSessionRepository;
import com.cafe.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.Clock;
import java.time.LocalDate;
import java.util.*;

@RestController
@RequestMapping("/api/expenses")
@PreAuthorize("hasAuthority('EXPENSE_MANAGE')")
@RequiredArgsConstructor
public class ExpenseController {
    private final JdbcTemplate jdbc;
    private final CashSessionRepository sessions;
    private final CurrentUser currentUser;
    private final AuditService audit;
    private final Clock clock;

    public record ExpenseRequest(@NotBlank String category, @NotBlank String description,
                                 @NotNull @Positive @Digits(integer = 10, fraction = 2) BigDecimal amount,
                                 LocalDate date, boolean paidFromCash) {
    }

    @GetMapping
    List<Map<String, Object>> list(@RequestParam(required = false)
                                   @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                   @RequestParam(required = false)
                                   @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        LocalDate end = to != null ? to : LocalDate.now(clock);
        LocalDate start = from != null ? from : end.withDayOfMonth(1);
        return jdbc.queryForList("select e.id, e.category, e.description, e.amount, e.expense_date::text as date, "
                        + "e.cash_session_id is not null as \"paidFromCash\", case when u.username = 'superadmin' then '—' else u.full_name end as \"user\" "
                        + "from expenses e join users u on u.id = e.user_id "
                        + "where e.expense_date between ? and ? order by e.expense_date desc, e.created_at desc",
                Date.valueOf(start), Date.valueOf(end));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Map<String, UUID> create(@Valid @RequestBody ExpenseRequest r) {
        UUID session = null;
        if (r.paidFromCash()) {
            session = sessions.lockOpen().map(CashSession::getId)
                    .orElseThrow(() -> ApiException.conflict("Aucune caisse ouverte"));
        }
        UUID id = jdbc.queryForObject("insert into expenses(user_id, cash_session_id, category, description, "
                        + "amount, expense_date) values (?,?,?,?,?,?) returning id", UUID.class,
                currentUser.id(), session, r.category(), r.description(), r.amount(),
                Date.valueOf(r.date() != null ? r.date() : LocalDate.now(clock)));
        audit.log("EXPENSE_CREATE", r.category() + " " + r.amount());
        return Map.of("id", id);
    }
}
