package com.waselflow.core.order;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class OrderDtos {

    private OrderDtos() {
    }

    public record LineInput(
            @NotNull UUID productId,
            @NotNull @Min(1) @Max(OrderPricing.MAX_QUANTITY) Integer quantity,
            @DecimalMin("0.00") @DecimalMax("100.00") @Digits(integer = 3, fraction = 2) BigDecimal discountPercent) {

        OrderService.LineRequest toRequest() {
            return new OrderService.LineRequest(productId, quantity, discountPercent);
        }
    }

    /** Create a draft (lines may be empty) or replace a draft's content. */
    public record OrderInput(
            @NotNull UUID customerId,
            @Size(max = 2000) String notes,
            @NotNull @Size(max = OrderPricing.MAX_LINES) List<@Valid @NotNull LineInput> lines,
            Long version) {

        List<OrderService.LineRequest> lineRequests() {
            return lines.stream().map(LineInput::toRequest).toList();
        }
    }

    /** Body for confirm / fulfill: optional optimistic-concurrency version. */
    public record TransitionInput(Long version) {
    }

    public record CancelInput(@Size(max = 500) String reason, Long version) {
    }

    public record LineResponse(UUID id, int position, UUID productId, String sku, String name, int quantity,
                               BigDecimal unitPrice, BigDecimal discountPercent, BigDecimal vatRate,
                               BigDecimal netAmount, BigDecimal taxAmount, BigDecimal totalAmount) {

        static LineResponse from(OrderLine l) {
            return new LineResponse(l.getId(), l.getPosition(), l.getProductId(), l.getSku(), l.getName(),
                    l.getQuantity(), l.getUnitPrice(), l.getDiscountPercent(), l.getVatRate(), l.getNetAmount(),
                    l.getTaxAmount(), l.getTotalAmount());
        }
    }

    public record OrderSummary(UUID id, String number, UUID customerId, OrderStatus status, String currency,
                               BigDecimal total, Instant createdAt, Instant confirmedAt) {

        static OrderSummary from(SalesOrder o) {
            return new OrderSummary(o.getId(), o.getNumber(), o.getCustomerId(), o.getStatus(), o.getCurrency(),
                    o.getTotal(), o.getCreatedAt(), o.getConfirmedAt());
        }
    }

    public record OrderResponse(UUID id, String number, UUID customerId, OrderStatus status, String currency,
                                String notes, BigDecimal subtotal, BigDecimal taxTotal, BigDecimal total,
                                List<LineResponse> lines, Instant createdAt, Instant updatedAt,
                                Instant confirmedAt, Instant fulfilledAt, Instant cancelledAt,
                                String cancelReason, Long version) {

        static OrderResponse from(SalesOrder o) {
            return new OrderResponse(o.getId(), o.getNumber(), o.getCustomerId(), o.getStatus(), o.getCurrency(),
                    o.getNotes(), o.getSubtotal(), o.getTaxTotal(), o.getTotal(),
                    o.getLines().stream().map(LineResponse::from).toList(), o.getCreatedAt(), o.getUpdatedAt(),
                    o.getConfirmedAt(), o.getFulfilledAt(), o.getCancelledAt(), o.getCancelReason(),
                    o.getVersion());
        }
    }
}
