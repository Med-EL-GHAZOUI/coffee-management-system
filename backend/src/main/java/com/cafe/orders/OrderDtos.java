package com.cafe.orders;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class OrderDtos {
    private OrderDtos() {
    }

    public record ItemRequest(@NotNull UUID productId, UUID variantId, @Positive @Max(999) int quantity,
                              List<UUID> supplementIds, @Size(max = 200) String note) {
    }

    /** {@code id} : fourni par l'appareil pour qu'un renvoi ne crée pas de doublon. */
    public record CreateOrder(UUID id, @NotNull OrderType orderType, UUID tableId,
                              @Size(max = 100) String customerName, @Size(max = 500) String note,
                              @NotEmpty List<@Valid ItemRequest> items) {
    }

    public record AddItems(@NotEmpty List<@Valid ItemRequest> items) {
    }

    public record ChangeStatus(@NotNull OrderStatus status) {
    }

    public record Cancel(@NotBlank String reason) {
    }

    public record Discount(@NotNull @PositiveOrZero BigDecimal amount) {
    }

    public record Transfer(@NotNull UUID tableId) {
    }

    public record Merge(@NotNull UUID sourceOrderId) {
    }

    public record ItemDto(UUID id, UUID productId, UUID variantId, String productName, int quantity,
                          BigDecimal unitPrice, BigDecimal subtotal, String supplements, String note) {
    }

    public record OrderDto(UUID id, Long orderNumber, UUID tableId, UUID userId, OrderType orderType,
                           OrderStatus status, PaymentStatus paymentStatus, String customerName, String note,
                           BigDecimal subtotal, BigDecimal discount, BigDecimal total, BigDecimal paid,
                           BigDecimal remaining, Instant createdAt, List<ItemDto> items) {
        public static OrderDto from(Order o) {
            return new OrderDto(o.getId(), o.getOrderNumber(), o.getTableId(), o.getUserId(), o.getOrderType(),
                    o.getStatus(), o.getPaymentStatus(), o.getCustomerName(), o.getNote(), o.getSubtotalAmount(),
                    o.getDiscountAmount(), o.getTotalAmount(), o.getPaidAmount(), o.remaining(), o.getCreatedAt(),
                    o.getItems().stream().map(i -> new ItemDto(i.getId(), i.getProductId(), i.getVariantId(),
                            i.getProductName(), i.getQuantity(), i.getUnitPrice(), i.getSubtotal(),
                            i.getSupplements(), i.getNote())).toList());
        }
    }
}
