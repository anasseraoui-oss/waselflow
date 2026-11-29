package com.waselflow.common.money;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Money rules shared by all services: amounts are {@link BigDecimal} with scale 2
 * (stored as NUMERIC(14,2)), rounded HALF_UP, default currency MAD.
 */
public final class Money {

    public static final String DEFAULT_CURRENCY = "MAD";
    public static final int SCALE = 2;
    public static final RoundingMode ROUNDING = RoundingMode.HALF_UP;
    /** Largest value NUMERIC(14,2) can hold. */
    public static final BigDecimal MAX_AMOUNT = new BigDecimal("999999999999.99");

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private Money() {
    }

    /** Rounds to 2 decimals, HALF_UP. */
    public static BigDecimal round(BigDecimal amount) {
        return amount.setScale(SCALE, ROUNDING);
    }

    /** {@code amount * percent / 100}, rounded to 2 decimals. */
    public static BigDecimal percentOf(BigDecimal amount, BigDecimal percent) {
        return round(amount.multiply(percent).divide(HUNDRED, SCALE + 4, ROUNDING));
    }

    public static BigDecimal zero() {
        return BigDecimal.ZERO.setScale(SCALE, ROUNDING);
    }
}
