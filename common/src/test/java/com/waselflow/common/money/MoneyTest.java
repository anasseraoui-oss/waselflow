package com.waselflow.common.money;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class MoneyTest {

    @Test
    void roundsHalfUpToTwoDecimals() {
        assertThat(Money.round(new BigDecimal("10.005"))).isEqualByComparingTo("10.01");
        assertThat(Money.round(new BigDecimal("10.004"))).isEqualByComparingTo("10.00");
        assertThat(Money.round(new BigDecimal("3")).scale()).isEqualTo(2);
    }

    @Test
    void percentOfRoundsOnce() {
        assertThat(Money.percentOf(new BigDecimal("99.99"), new BigDecimal("20"))).isEqualByComparingTo("20.00");
        assertThat(Money.percentOf(new BigDecimal("0.05"), new BigDecimal("10"))).isEqualByComparingTo("0.01");
        assertThat(Money.percentOf(new BigDecimal("123.45"), new BigDecimal("7"))).isEqualByComparingTo("8.64");
    }
}
