package com.waselflow.core.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.waselflow.common.error.BusinessRuleException;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class OrderPricingTest {

    @Test
    void pricesLineWithoutDiscount() {
        OrderPricing.LineAmounts a = OrderPricing.priceLine(new BigDecimal("100.00"), 3, BigDecimal.ZERO,
                new BigDecimal("20"));
        assertThat(a.net()).isEqualByComparingTo("300.00");
        assertThat(a.tax()).isEqualByComparingTo("60.00");
        assertThat(a.total()).isEqualByComparingTo("360.00");
    }

    @Test
    void appliesDiscountBeforeVatAndRoundsHalfUp() {
        // gross 3 x 19.99 = 59.97; discount 12.5% = 7.49625 -> 7.50; net 52.47; VAT 7% = 3.6729 -> 3.67
        OrderPricing.LineAmounts a = OrderPricing.priceLine(new BigDecimal("19.99"), 3, new BigDecimal("12.5"),
                new BigDecimal("7"));
        assertThat(a.net()).isEqualByComparingTo("52.47");
        assertThat(a.tax()).isEqualByComparingTo("3.67");
        assertThat(a.total()).isEqualByComparingTo("56.14");
    }

    @Test
    void fullDiscountGivesZero() {
        OrderPricing.LineAmounts a = OrderPricing.priceLine(new BigDecimal("50"), 2, new BigDecimal("100"),
                new BigDecimal("20"));
        assertThat(a.total()).isEqualByComparingTo("0.00");
    }

    @Test
    void totalsAreSumsOfRoundedLines() {
        OrderPricing.Totals t = OrderPricing.sum(List.of(
                new OrderPricing.LineAmounts(new BigDecimal("52.47"), new BigDecimal("3.67"), new BigDecimal("56.14")),
                new OrderPricing.LineAmounts(new BigDecimal("300.00"), new BigDecimal("60.00"), new BigDecimal("360.00"))));
        assertThat(t.subtotal()).isEqualByComparingTo("352.47");
        assertThat(t.taxTotal()).isEqualByComparingTo("63.67");
        assertThat(t.total()).isEqualByComparingTo("416.14");
    }

    @Test
    void rejectsInvalidQuantityAndDiscount() {
        assertThatThrownBy(() -> OrderPricing.priceLine(BigDecimal.ONE, 0, BigDecimal.ZERO, BigDecimal.TEN))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("Quantity");
        assertThatThrownBy(() -> OrderPricing.priceLine(BigDecimal.ONE, 1, new BigDecimal("100.01"), BigDecimal.TEN))
                .isInstanceOf(BusinessRuleException.class).hasMessageContaining("Discount");
        assertThatThrownBy(() -> OrderPricing.priceLine(BigDecimal.ONE, 1, new BigDecimal("-1"), BigDecimal.TEN))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void rejectsAmountsBeyondNumericColumn() {
        assertThatThrownBy(() -> OrderPricing.priceLine(new BigDecimal("999999999999.99"), 2, BigDecimal.ZERO,
                BigDecimal.ZERO))
                .isInstanceOf(BusinessRuleException.class)
                .extracting(e -> ((BusinessRuleException) e).code()).isEqualTo("amount_too_large");
    }

    @Test
    void orderNumberFormat() {
        assertThat(OrderNumberGenerator.format(2026, 42)).isEqualTo("SO-2026-000042");
    }
}
