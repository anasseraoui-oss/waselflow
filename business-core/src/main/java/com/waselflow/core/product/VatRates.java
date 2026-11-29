package com.waselflow.core.product;

import com.waselflow.common.error.BusinessRuleException;
import java.math.BigDecimal;
import java.util.List;

/** Moroccan VAT (TVA) rates allowed on products: 0, 7, 10, 14 and 20 percent. */
public final class VatRates {

    public static final List<BigDecimal> ALLOWED = List.of(
            BigDecimal.ZERO, BigDecimal.valueOf(7), BigDecimal.TEN, BigDecimal.valueOf(14), BigDecimal.valueOf(20));

    private VatRates() {
    }

    public static BigDecimal require(BigDecimal rate) {
        if (rate == null || ALLOWED.stream().noneMatch(allowed -> allowed.compareTo(rate) == 0)) {
            throw new BusinessRuleException("invalid_vat_rate", "VAT rate must be one of 0, 7, 10, 14, 20");
        }
        return rate.setScale(2);
    }
}
