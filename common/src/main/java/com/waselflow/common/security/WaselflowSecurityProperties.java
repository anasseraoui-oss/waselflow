package com.waselflow.common.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * WaselFlow-specific security settings. The issuer and JWK set URI use the standard
 * {@code spring.security.oauth2.resourceserver.jwt.*} properties.
 *
 * @param audience when set, tokens must contain it in {@code aud} (empty = not checked)
 */
@ConfigurationProperties(prefix = "waselflow.security")
public record WaselflowSecurityProperties(String audience) {
}
