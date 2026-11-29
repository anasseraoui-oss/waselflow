package com.waselflow.core.product;

import com.waselflow.common.error.BusinessRuleException;
import com.waselflow.common.money.Money;
import java.math.BigDecimal;

/** Editable product data, normalized and checked against catalog rules. */
public record ProductDetails(String sku, String name, String description, String unit, BigDecimal unitPrice,
                             BigDecimal vatRate) {

    public ProductDetails {
        sku = sku == null ? null : sku.trim();
        name = name == null ? null : name.trim();
        description = description == null || description.isBlank() ? null : description.trim();
        unit = unit == null || unit.isBlank() ? "unit" : unit.trim();
        if (unitPrice == null || unitPrice.signum() < 0) {
            throw new BusinessRuleException("invalid_unit_price", "Unit price must be zero or positive");
        }
        if (unitPrice.stripTrailingZeros().scale() > Money.SCALE) {
            throw new BusinessRuleException("invalid_unit_price", "Unit price must have at most 2 decimals");
        }
        if (unitPrice.compareTo(Money.MAX_AMOUNT) > 0) {
            throw new BusinessRuleException("amount_too_large", "Unit price is too large");
        }
        unitPrice = Money.round(unitPrice);
        vatRate = VatRates.require(vatRate);
    }
}
