package com.waselflow.core.order;

import com.waselflow.common.money.Money;
import java.math.BigDecimal;
import java.util.UUID;

/** A line priced from a product snapshot, ready to be attached to an order. */
public record PricedLine(UUID productId, String sku, String name, int quantity, BigDecimal unitPrice,
                         BigDecimal discountPercent, BigDecimal vatRate, OrderPricing.LineAmounts amounts) {

    public static PricedLine of(UUID productId, String sku, String name, int quantity, BigDecimal unitPrice,
                                BigDecimal discountPercent, BigDecimal vatRate) {
        BigDecimal discount = Money.round(discountPercent == null ? BigDecimal.ZERO : discountPercent);
        return new PricedLine(productId, sku, name, quantity, unitPrice, discount, vatRate,
                OrderPricing.priceLine(unitPrice, quantity, discount, vatRate));
    }
}
