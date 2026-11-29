package com.waselflow.core;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.waselflow.common.test.TestJwts;
import com.waselflow.common.test.TestcontainersConfiguration;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** Shared setup: full application, real PostgreSQL + Kafka, MockMvc with Keycloak-shaped JWTs. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
public abstract class CoreIntegrationTest {

    @Autowired
    protected MockMvc mvc;

    protected static JwtRequestPostProcessor admin(UUID tenant) {
        return TestJwts.user(tenant, "ADMIN");
    }

    protected static JwtRequestPostProcessor staff(UUID tenant) {
        return TestJwts.user(tenant, "STAFF");
    }

    protected String createCustomer(UUID tenant, String name, String ice) throws Exception {
        String type = ice == null ? "INDIVIDUAL" : "COMPANY";
        String iceJson = ice == null ? "null" : "\"" + ice + "\"";
        String body = mvc.perform(post("/api/customers").with(admin(tenant)).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"type":"%s","name":"%s","ice":%s,"email":"contact@example.ma","city":"Casablanca"}
                                """.formatted(type, name, iceJson)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    protected String createProduct(UUID tenant, String sku, String price, String vat) throws Exception {
        String body = mvc.perform(post("/api/products").with(admin(tenant)).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"sku":"%s","name":"Product %s","unitPrice":%s,"vatRate":%s}
                                """.formatted(sku, sku, price, vat)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    protected String createOrder(UUID tenant, String customerId, String linesJson) throws Exception {
        String body = mvc.perform(post("/api/orders").with(staff(tenant)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customerId\":\"%s\",\"lines\":%s}".formatted(customerId, linesJson)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    protected static String uniqueSku() {
        return "SKU-" + UUID.randomUUID().toString().substring(0, 8);
    }
}
