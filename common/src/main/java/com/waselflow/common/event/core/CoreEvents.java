package com.waselflow.common.event.core;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Event contracts published by business-core (topic names: see {@code waselflow.topics.*}
 * and docs/MANUAL_SETUP.md). Payloads are snapshots, so consumers never need to call back
 * business-core to process them.
 */
public final class CoreEvents {

    public static final String CUSTOMER_CREATED = "CustomerCreated";
    public static final String CUSTOMER_UPDATED = "CustomerUpdated";
    public static final String ORDER_CONFIRMED = "OrderConfirmed";
    public static final String ORDER_CANCELLED = "OrderCancelled";
    public static final String ORDER_FULFILLED = "OrderFulfilled";

    public static final String AGGREGATE_CUSTOMER = "Customer";
    public static final String AGGREGATE_ORDER = "Order";

    private CoreEvents() {
    }

    /** Payload of CustomerCreated and CustomerUpdated. */
    public record CustomerChanged(
            UUID customerId,
            String type,
            String name,
            String ice,
            String email,
            String phone,
            String city,
            String address,
            boolean active) {
    }

    /** Payload of OrderConfirmed: everything finance needs to invoice the order. */
    public record OrderConfirmed(
            UUID orderId,
            String orderNumber,
            CustomerChanged customer,
            String currency,
            BigDecimal subtotal,
            BigDecimal taxTotal,
            BigDecimal total,
            Instant confirmedAt,
            List<OrderLine> lines) {
    }

    public record OrderLine(
            UUID productId,
            String sku,
            String name,
            int quantity,
            BigDecimal unitPrice,
            BigDecimal discountPercent,
            BigDecimal taxRate,
            BigDecimal netAmount,
            BigDecimal taxAmount,
            BigDecimal totalAmount) {
    }

    /** Payload of OrderCancelled (only emitted for orders that had been confirmed). */
    public record OrderCancelled(UUID orderId, String orderNumber, String reason, Instant cancelledAt) {
    }

    /** Payload of OrderFulfilled. */
    public record OrderFulfilled(UUID orderId, String orderNumber, Instant fulfilledAt) {
    }
}
