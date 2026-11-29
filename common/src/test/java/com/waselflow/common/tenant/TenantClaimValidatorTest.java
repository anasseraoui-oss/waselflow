package com.waselflow.common.tenant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

class TenantClaimValidatorTest {

    private final TenantClaimValidator validator = new TenantClaimValidator();

    @Test
    void acceptsUuidTenant() {
        assertThat(validator.validate(jwt(UUID.randomUUID().toString())).hasErrors()).isFalse();
    }

    @Test
    void rejectsMissingTenant() {
        assertThat(validator.validate(jwt(null)).hasErrors()).isTrue();
    }

    @Test
    void rejectsMalformedTenant() {
        assertThat(validator.validate(jwt("acme")).hasErrors()).isTrue();
        assertThat(validator.validate(jwt(" ")).hasErrors()).isTrue();
    }

    @Test
    void parseRejectsGarbage() {
        assertThatThrownBy(() -> TenantContext.parse("not-a-uuid")).isInstanceOf(TenantRequiredException.class);
        assertThatThrownBy(() -> TenantContext.parse(null)).isInstanceOf(TenantRequiredException.class);
    }

    @Test
    void requireTenantIdFailsWithoutAuthentication() {
        assertThatThrownBy(TenantContext::requireTenantId).isInstanceOf(TenantRequiredException.class);
    }

    private static Jwt jwt(String tenant) {
        Jwt.Builder builder = Jwt.withTokenValue("t").header("alg", "none").subject("u")
                .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60));
        if (tenant != null) {
            builder.claim(TenantContext.TENANT_CLAIM, tenant);
        }
        return builder.build();
    }
}
