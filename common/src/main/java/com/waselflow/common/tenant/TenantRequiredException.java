package com.waselflow.common.tenant;

/** The caller has no valid {@code tenant_id} claim. Mapped to HTTP 403. */
public class TenantRequiredException extends RuntimeException {

    public TenantRequiredException() {
        super("A valid tenant_id claim is required");
    }
}
