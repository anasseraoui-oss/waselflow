package com.waselflow.core.order;

import com.waselflow.common.error.BusinessRuleException;
import com.waselflow.common.money.Money;
import java.math.BigDecimal;
import java.util.List;

/**
 * Pricing rules for sales order lines (pure functions, no I/O).
 *
 * <ul>
 *   <li>gross = unit price x quantity</li>
 *   <li>discount = gross x discount% (rounded HALF_UP to 2 decimals)</li>
 *   <li>net = gross - discount</li>
 *   <li>tax = net x VAT% (rounded per line)</li>
 *   <li>total = net + tax; order totals are sums of the rounded line amounts</li>
 * </ul>
 */
public final class OrderPricing {

    public static final int MAX_LINES = 200;
    public static final int MAX_QUANTITY = 1_000_000;
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private OrderPricing() {
    }

    public record LineAmounts(BigDecimal net, BigDecimal tax, BigDecimal total) {
    }

    public record Totals(BigDecimal subtotal, BigDecimal taxTotal, BigDecimal total) {
    }

    public static LineAmounts priceLine(BigDecimal unitPrice, int quantity, BigDecimal discountPercent,
                                        BigDecimal vatRate) {
        if (quantity < 1 || quantity > MAX_QUANTITY) {
            throw new BusinessRuleException("invalid_quantity", "Quantity must be between 1 and " + MAX_QUANTITY);
        }
        if (discountPercent.signum() < 0 || discountPercent.compareTo(HUNDRED) > 0) {
            throw new BusinessRuleException("invalid_discount", "Discount must be between 0 and 100 percent");
        }
        BigDecimal gross = Money.round(unitPrice.multiply(BigDecimal.valueOf(quantity)));
        BigDecimal discount = Money.percentOf(gross, discountPercent);
        BigDecimal net = gross.subtract(discount);
        BigDecimal tax = Money.percentOf(net, vatRate);
        BigDecimal total = net.add(tax);
        if (total.compareTo(Money.MAX_AMOUNT) > 0) {
            throw new BusinessRuleException("amount_too_large", "Line total is too large");
        }
        return new LineAmounts(net, tax, total);
    }

    public static Totals sum(List<LineAmounts> lines) {
        BigDecimal subtotal = Money.zero();
        BigDecimal tax = Money.zero();
        for (LineAmounts line : lines) {
            subtotal = subtotal.add(line.net());
            tax = tax.add(line.tax());
        }
        BigDecimal total = subtotal.add(tax);
        if (total.compareTo(Money.MAX_AMOUNT) > 0) {
            throw new BusinessRuleException("amount_too_large", "Order total is too large");
        }
        return new Totals(subtotal, tax, total);
    }
}
