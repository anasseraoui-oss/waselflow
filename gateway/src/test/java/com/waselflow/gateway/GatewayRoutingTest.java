package com.waselflow.gateway;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockJwt;

import java.io.IOException;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class GatewayRoutingTest {

    static final MockWebServer backend = new MockWebServer();

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) throws IOException {
        backend.start();
        String url = "http://localhost:" + backend.getPort();
        registry.add("BUSINESS_CORE_URL", () -> url);
        registry.add("FINANCE_URL", () -> url);
        registry.add("NETWORK_URL", () -> url);
        registry.add("KEYCLOAK_ISSUER_URI", () -> "http://issuer.test/realms/test");
        registry.add("KEYCLOAK_JWK_SET_URI", () -> "http://localhost:1/certs");
    }

    @AfterAll
    static void stop() throws IOException {
        backend.shutdown();
    }

    @Autowired
    WebTestClient client;

    @Test
    void unauthenticatedApiCallIsRejectedWithProblem() {
        client.get().uri("/api/core/customers").exchange()
                .expectStatus().isUnauthorized()
                .expectBody().jsonPath("$.code").isEqualTo("unauthorized");
    }

    @Test
    void routesAndRewritesPathPerService() throws InterruptedException {
        for (String[] route : new String[][]{
                {"/api/core/customers?page=1", "/api/customers?page=1"},
                {"/api/finance/invoices", "/api/invoices"},
                {"/api/network/partners", "/api/partners"}}) {
            backend.enqueue(new MockResponse().setResponseCode(200).setBody("{}")
                    .addHeader("Content-Type", "application/json"));
            client.mutateWith(mockJwt().jwt(j -> j.claim("tenant_id", UUID.randomUUID().toString())))
                    .get().uri(route[0]).exchange()
                    .expectStatus().isOk();
            RecordedRequest recorded = backend.takeRequest(5, TimeUnit.SECONDS);
            assertThat(recorded).isNotNull();
            assertThat(recorded.getPath()).isEqualTo(route[1]);
        }
    }

    @Test
    void unknownPathsAreDenied() {
        client.mutateWith(mockJwt()).get().uri("/internal/secret").exchange().expectStatus().isForbidden();
    }

    @Test
    void healthIsPublic() {
        client.get().uri("/actuator/health").exchange().expectStatus().isOk();
    }

    @Test
    void tenantClaimIsMandatory() {
        Jwt base = Jwt.withTokenValue("t").header("alg", "none").subject("u")
                .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60)).build();
        assertThat(GatewaySecurityConfig.validateTenant(base).hasErrors()).isTrue();
        Jwt bad = Jwt.withTokenValue("t").header("alg", "none").claim("tenant_id", "acme").build();
        assertThat(GatewaySecurityConfig.validateTenant(bad).hasErrors()).isTrue();
        Jwt good = Jwt.withTokenValue("t").header("alg", "none").claim("tenant_id", UUID.randomUUID().toString())
                .build();
        assertThat(GatewaySecurityConfig.validateTenant(good).hasErrors()).isFalse();
    }
}
