package com.waselflow.common.test;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import com.waselflow.common.security.JwtRolesConverter;
import com.waselflow.common.tenant.TenantContext;
import java.util.List;
import java.util.UUID;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;

/** MockMvc JWTs shaped like the Keycloak tokens described in docs/MANUAL_SETUP.md. */
public final class TestJwts {

    private TestJwts() {
    }

    /** A user of {@code tenantId} with the given roles (e.g. "ADMIN", "STAFF"). */
    public static JwtRequestPostProcessor user(UUID tenantId, String... roles) {
        return jwt()
                .jwt(builder -> builder
                        .subject("user-" + tenantId)
                        .claim(TenantContext.TENANT_CLAIM, tenantId.toString())
                        .claim(JwtRolesConverter.ROLES_CLAIM, List.of(roles)))
                .authorities(new JwtRolesConverter());
    }

    /** An authenticated token that has no tenant_id claim. */
    public static JwtRequestPostProcessor withoutTenant(String... roles) {
        return jwt()
                .jwt(builder -> builder.subject("no-tenant").claim(JwtRolesConverter.ROLES_CLAIM, List.of(roles)))
                .authorities(new JwtRolesConverter());
    }
}
