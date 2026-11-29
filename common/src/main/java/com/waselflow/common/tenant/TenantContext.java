package com.waselflow.common.tenant;

import java.util.Optional;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/**
 * The single source of the current tenant: the {@code tenant_id} claim of the validated JWT.
 *
 * <p>Tenant IDs are never read from request bodies, query parameters, paths or tool arguments.
 * Controllers call {@link #requireTenantId()} and pass the value explicitly to services, so that
 * Kafka consumers can pass the tenant of the event they process through the same service API.
 */
public final class TenantContext {

    public static final String TENANT_CLAIM = "tenant_id";

    private TenantContext() {
    }

    /** Tenant of the authenticated caller, or {@link TenantRequiredException} (HTTP 403). */
    public static UUID requireTenantId() {
        return currentJwt()
                .map(jwt -> parse(jwt.getClaimAsString(TENANT_CLAIM)))
                .orElseThrow(TenantRequiredException::new);
    }

    /** Subject ({@code sub}) of the authenticated caller, used for audit columns. */
    public static String requireUserId() {
        return currentJwt()
                .map(Jwt::getSubject)
                .filter(s -> !s.isBlank())
                .orElseThrow(TenantRequiredException::new);
    }

    /** Parses a tenant claim value; any missing or malformed value is rejected. */
    public static UUID parse(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new TenantRequiredException();
        }
        try {
            return UUID.fromString(raw.trim());
        } catch (IllegalArgumentException e) {
            throw new TenantRequiredException();
        }
    }

    private static Optional<Jwt> currentJwt() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof JwtAuthenticationToken token && token.isAuthenticated()) {
            return Optional.of(token.getToken());
        }
        return Optional.empty();
    }
}
