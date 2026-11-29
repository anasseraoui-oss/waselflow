package com.waselflow.core.customer;

import com.waselflow.common.error.BusinessRuleException;
import java.util.Locale;

/** Editable customer data, normalized (trimmed, blank = null, lower-case email). */
public record CustomerDetails(CustomerType type, String name, String ice, String email, String phone,
                              String city, String address) {

    public CustomerDetails {
        name = clean(name);
        ice = clean(ice);
        email = clean(email);
        if (email != null) {
            email = email.toLowerCase(Locale.ROOT);
        }
        phone = clean(phone);
        city = clean(city);
        address = clean(address);
        if (type == CustomerType.COMPANY && ice == null) {
            throw new BusinessRuleException("customer_ice_required", "A company customer must have an ICE");
        }
    }

    private static String clean(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
