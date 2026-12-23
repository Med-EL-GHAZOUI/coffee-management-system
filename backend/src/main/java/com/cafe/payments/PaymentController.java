package com.cafe.payments;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class PaymentController {
    private static final String CASH = "hasAuthority('CASH_MANAGE')";

    private final PaymentService service;
    private final CashService cash;
    private final ReceiptService receipts;
    private final PaymentRepository payments;
    private final CashSessionRepository sessions;

    public record PayRequest(@NotNull @Positive @Digits(integer = 10, fraction = 2) BigDecimal amount,
                             @NotNull PaymentMethod method, @NotBlank @Size(max = 80) String idempotencyKey) {
    }

    public record Amount(@NotNull @PositiveOrZero @Digits(integer = 10, fraction = 2) BigDecimal amount) {
    }

    public record CurrentSession(CashSession session, BigDecimal expectedAmount) {
    }

    @PostMapping("/orders/{id}/payments")
    @PreAuthorize("hasAuthority('PAYMENT_PROCESS')")
    @ResponseStatus(HttpStatus.CREATED)
    Payment pay(@PathVariable UUID id, @Valid @RequestBody PayRequest request) {
        return service.pay(id, request.amount(), request.method(), request.idempotencyKey());
    }

    @GetMapping("/orders/{id}/payments")
    List<Payment> payments(@PathVariable UUID id) {
        return payments.findByOrderIdOrderByPaidAt(id);
    }

    @GetMapping(value = "/orders/{id}/receipt", produces = MediaType.TEXT_PLAIN_VALUE + ";charset=UTF-8")
    String receipt(@PathVariable UUID id) {
        return receipts.receipt(id);
    }

    @GetMapping("/cash/current")
    @PreAuthorize(CASH)
    CurrentSession current() {
        return sessions.findByClosedAtIsNull()
                .map(s -> new CurrentSession(s, cash.expected(s)))
                .orElseGet(() -> new CurrentSession(null, null));
    }

    @GetMapping("/cash/sessions")
    @PreAuthorize(CASH)
    List<CashSession> history() {
        return sessions.findTop60ByOrderByOpenedAtDesc();
    }

    @PostMapping("/cash/open")
    @PreAuthorize(CASH)
    @ResponseStatus(HttpStatus.CREATED)
    CashSession open(@Valid @RequestBody Amount request) {
        return cash.open(request.amount());
    }

    @PostMapping("/cash/close")
    @PreAuthorize(CASH)
    CashSession close(@Valid @RequestBody Amount request) {
        return cash.close(request.amount());
    }
}
