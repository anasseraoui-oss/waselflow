package com.waselflow.core.product;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.waselflow.common.error.BusinessRuleException;
import com.waselflow.core.customer.CustomerDetails;
import com.waselflow.core.customer.CustomerType;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class CatalogRulesTest {

    @Test
    void acceptsMoroccanVatRates() {
        for (String rate : new String[]{"0", "7", "10", "14", "20", "20.00"}) {
            assertThat(VatRates.require(new BigDecimal(rate))).isEqualByComparingTo(rate);
        }
    }

    @Test
    void rejectsOtherVatRates() {
        assertThatThrownBy(() -> VatRates.require(new BigDecimal("19.6")))
                .isInstanceOf(BusinessRuleException.class)
                .extracting(e -> ((BusinessRuleException) e).code()).isEqualTo("invalid_vat_rate");
        assertThatThrownBy(() -> VatRates.require(null)).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void productDetailsNormalizeAndValidatePrice() {
        ProductDetails d = new ProductDetails(" SKU-1 ", " Thé vert ", " ", null, new BigDecimal("12.5"),
                new BigDecimal("20"));
        assertThat(d.sku()).isEqualTo("SKU-1");
        assertThat(d.name()).isEqualTo("Thé vert");
        assertThat(d.description()).isNull();
        assertThat(d.unit()).isEqualTo("unit");
        assertThat(d.unitPrice()).isEqualByComparingTo("12.50");
        assertThat(d.unitPrice().scale()).isEqualTo(2);

        assertThatThrownBy(() -> new ProductDetails("S", "N", null, null, new BigDecimal("-1"), BigDecimal.TEN))
                .isInstanceOf(BusinessRuleException.class);
        assertThatThrownBy(() -> new ProductDetails("S", "N", null, null, new BigDecimal("1.234"), BigDecimal.TEN))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void companyCustomerRequiresIce() {
        assertThatThrownBy(() -> new CustomerDetails(CustomerType.COMPANY, "Acme", " ", null, null, null, null))
                .isInstanceOf(BusinessRuleException.class)
                .extracting(e -> ((BusinessRuleException) e).code()).isEqualTo("customer_ice_required");

        CustomerDetails person = new CustomerDetails(CustomerType.INDIVIDUAL, " Amina ", null, " A@B.MA ", "", null, null);
        assertThat(person.name()).isEqualTo("Amina");
        assertThat(person.email()).isEqualTo("a@b.ma");
        assertThat(person.phone()).isNull();
    }
}
