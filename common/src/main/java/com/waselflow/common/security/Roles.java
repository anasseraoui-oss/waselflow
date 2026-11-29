package com.waselflow.common.security;

/**
 * Application roles carried in the JWT {@code roles} claim (values ADMIN, MANAGER, STAFF).
 * They become Spring authorities {@code ROLE_ADMIN}, {@code ROLE_MANAGER}, {@code ROLE_STAFF}.
 * The constants below are SpEL expressions for {@code @PreAuthorize}.
 */
public final class Roles {

    public static final String ADMIN = "ADMIN";
    public static final String MANAGER = "MANAGER";
    public static final String STAFF = "STAFF";

    /** Any member of the tenant. */
    public static final String ANY_MEMBER = "hasAnyRole('ADMIN','MANAGER','STAFF')";
    /** Managers and administrators. */
    public static final String MANAGEMENT = "hasAnyRole('ADMIN','MANAGER')";
    /** Administrators only. */
    public static final String ADMIN_ONLY = "hasRole('ADMIN')";

    private Roles() {
    }
}
