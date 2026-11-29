package com.waselflow.common.tenant;

import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

/** Rejects tokens (HTTP 401) whose {@code tenant_id} claim is missing or not a UUID. */
public class TenantClaimValidator implements OAuth2TokenValidator<Jwt> {

    private static final OAuth2Error INVALID_TENANT =
            new OAuth2Error("invalid_token", "The tenant_id claim is missing or not a UUID", null);

    @Override
    public OAuth2TokenValidatorResult validate(Jwt jwt) {
        try {
            TenantContext.parse(jwt.getClaimAsString(TenantContext.TENANT_CLAIM));
            return OAuth2TokenValidatorResult.success();
        } catch (TenantRequiredException e) {
            return OAuth2TokenValidatorResult.failure(INVALID_TENANT);
        }
    }
}
