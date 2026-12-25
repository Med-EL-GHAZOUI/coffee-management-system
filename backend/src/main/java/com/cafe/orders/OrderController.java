package com.cafe.orders;

import com.cafe.common.ApiException;
import com.cafe.orders.OrderDtos.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {
    private static final String CREATE = "hasAuthority('ORDER_CREATE')";

    private final OrderService service;
    private final OrderRepository orders;
    private final Clock clock;

    @GetMapping("/open")
    @Transactional(readOnly = true)
    public List<OrderDto> open() {
        return orders.findByStatusInOrderByCreatedAt(OrderService.OPEN).stream().map(OrderDto::from).toList();
    }

    /** Historique d'une journée (heure du café), aujourd'hui par défaut. */
    @GetMapping
    @Transactional(readOnly = true)
    public List<OrderDto> history(@RequestParam(required = false)
                                  @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        LocalDate day = date != null ? date : LocalDate.now(clock);
        return orders.findByCreatedAtGreaterThanEqualAndCreatedAtLessThanOrderByCreatedAtDesc(
                        day.atStartOfDay(clock.getZone()).toInstant(),
                        day.plusDays(1).atStartOfDay(clock.getZone()).toInstant())
                .stream().map(OrderDto::from).toList();
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public OrderDto get(@PathVariable UUID id) {
        return orders.findById(id).map(OrderDto::from).orElseThrow(() -> ApiException.notFound("Commande"));
    }

    @PostMapping
    @PreAuthorize(CREATE)
    @ResponseStatus(HttpStatus.CREATED)
    OrderDto create(@Valid @RequestBody CreateOrder request) {
        return service.create(request);
    }

    @PostMapping("/{id}/items")
    @PreAuthorize(CREATE)
    OrderDto addItems(@PathVariable UUID id, @Valid @RequestBody AddItems request) {
        return service.addItems(id, request);
    }

    @DeleteMapping("/{id}/items/{itemId}")
    @PreAuthorize(CREATE)
    OrderDto removeItem(@PathVariable UUID id, @PathVariable UUID itemId) {
        return service.removeItem(id, itemId);
    }

    @PostMapping("/{id}/status")
    @PreAuthorize("hasAuthority('ORDER_PREPARE')")
    OrderDto status(@PathVariable UUID id, @Valid @RequestBody ChangeStatus request) {
        return service.changeStatus(id, request.status());
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAuthority('ORDER_CANCEL')")
    OrderDto cancel(@PathVariable UUID id, @Valid @RequestBody Cancel request) {
        return service.cancel(id, request.reason());
    }

    @PostMapping("/{id}/discount")
    @PreAuthorize("hasAuthority('ORDER_DISCOUNT')")
    OrderDto discount(@PathVariable UUID id, @Valid @RequestBody Discount request) {
        return service.discount(id, request.amount());
    }

    @PostMapping("/{id}/transfer")
    @PreAuthorize(CREATE)
    OrderDto transfer(@PathVariable UUID id, @Valid @RequestBody Transfer request) {
        return service.transfer(id, request.tableId());
    }

    @PostMapping("/{id}/merge")
    @PreAuthorize(CREATE)
    OrderDto merge(@PathVariable UUID id, @Valid @RequestBody Merge request) {
        return service.merge(id, request.sourceOrderId());
    }
}
