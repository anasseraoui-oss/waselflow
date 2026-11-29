package com.waselflow.core;

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/** Tenant B must not see or touch anything of tenant A, whatever IDs it guesses. */
class TenantIsolationIT extends CoreIntegrationTest {

    private final UUID tenantA = UUID.randomUUID();
    private final UUID tenantB = UUID.randomUUID();
    private String customerA;
    private String productA;
    private String orderA;

    @BeforeEach
    void seedTenantA() throws Exception {
        customerA = createCustomer(tenantA, "Atlas SARL", "001234567000089");
        productA = createProduct(tenantA, uniqueSku(), "100.00", "20");
        orderA = createOrder(tenantA, customerA, "[{\"productId\":\"%s\",\"quantity\":1}]".formatted(productA));
    }

    @Test
    void otherTenantCannotReadResourcesById() throws Exception {
        mvc.perform(get("/api/customers/" + customerA).with(admin(tenantB))).andExpect(status().isNotFound());
        mvc.perform(get("/api/products/" + productA).with(admin(tenantB))).andExpect(status().isNotFound());
        mvc.perform(get("/api/orders/" + orderA).with(admin(tenantB))).andExpect(status().isNotFound());
        mvc.perform(get("/api/orders/" + orderA).with(admin(tenantA))).andExpect(status().isOk());
    }

    @Test
    void listsOnlyContainOwnTenantData() throws Exception {
        createCustomer(tenantB, "Rif Trading", null);
        mvc.perform(get("/api/customers").with(admin(tenantB)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[*].id", everyItem(not(customerA))));
        mvc.perform(get("/api/products").with(admin(tenantB)))
                .andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/orders").with(admin(tenantB)))
                .andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/orders").param("customerId", customerA).with(admin(tenantB)))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void otherTenantCannotModifyResources() throws Exception {
        mvc.perform(put("/api/customers/" + customerA).with(admin(tenantB)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"INDIVIDUAL\",\"name\":\"Hijack\",\"active\":true}"))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/products/" + productA).with(admin(tenantB)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sku\":\"X\",\"name\":\"Hijack\",\"unitPrice\":1,\"vatRate\":20,\"active\":true}"))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/orders/" + orderA + "/confirm").with(admin(tenantB)))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/orders/" + orderA + "/cancel").with(admin(tenantB)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/orders/" + orderA).with(admin(tenantA)))
                .andExpect(jsonPath("$.status").value("DRAFT"));
    }

    @Test
    void otherTenantCannotReferenceForeignCustomerOrProduct() throws Exception {
        String customerB = createCustomer(tenantB, "Sous Export", null);
        mvc.perform(post("/api/orders").with(admin(tenantB)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customerId\":\"%s\",\"lines\":[]}".formatted(customerA)))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/orders").with(admin(tenantB)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customerId\":\"%s\",\"lines\":[{\"productId\":\"%s\",\"quantity\":1}]}"
                                .formatted(customerB, productA)))
                .andExpect(status().isNotFound());
    }

    @Test
    void sameIceAndSkuAreAllowedAcrossTenants() throws Exception {
        createCustomer(tenantB, "Atlas SARL bis", "001234567000089");
    }

    @Test
    void tenantInBodyIsIgnored() throws Exception {
        String body = mvc.perform(post("/api/customers").with(admin(tenantB)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"INDIVIDUAL\",\"name\":\"Sneaky\",\"tenantId\":\"%s\"}".formatted(tenantA)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String id = com.jayway.jsonpath.JsonPath.read(body, "$.id");
        mvc.perform(get("/api/customers/" + id).with(admin(tenantA))).andExpect(status().isNotFound());
        mvc.perform(get("/api/customers/" + id).with(admin(tenantB))).andExpect(status().isOk());
    }
}
