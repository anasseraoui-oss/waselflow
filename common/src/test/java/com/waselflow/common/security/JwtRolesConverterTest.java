package com.waselflow.common.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

class JwtRolesConverterTest {

    private final JwtRolesConverter converter = new JwtRolesConverter();

    @Test
    void mapsRolesToUppercaseRoleAuthorities() {
        Jwt jwt = base().claim("roles", List.of("admin", "Staff", "ROLE_manager", " ", "admin")).build();
        assertThat(converter.convert(jwt)).extracting(GrantedAuthority::getAuthority)
                .containsExactly("ROLE_ADMIN", "ROLE_STAFF", "ROLE_MANAGER");
    }

    @Test
    void noRolesClaimMeansNoAuthorities() {
        assertThat(converter.convert(base().build())).isEmpty();
    }

    @Test
    void audienceValidatorRequiresConfiguredAudience() {
        AudienceValidator validator = new AudienceValidator("waselflow-api");
        assertThat(validator.validate(base().audience(List.of("waselflow-api")).build()).hasErrors()).isFalse();
        assertThat(validator.validate(base().audience(List.of("other")).build()).hasErrors()).isTrue();
        assertThat(validator.validate(base().build()).hasErrors()).isTrue();
    }

    private static Jwt.Builder base() {
        return Jwt.withTokenValue("t").header("alg", "none").subject("u")
                .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60));
    }
}
