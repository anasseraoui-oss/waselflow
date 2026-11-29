package com.waselflow.common.error;

/**
 * A business rule rejects the request (e.g. confirming an empty order). HTTP 422.
 * {@code code} is a stable snake_case identifier clients and translations key on.
 */
public class BusinessRuleException extends RuntimeException {

    private final String code;

    public BusinessRuleException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String code() {
        return code;
    }
}
