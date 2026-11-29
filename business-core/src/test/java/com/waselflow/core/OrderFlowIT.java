package com.waselflow.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.waselflow.common.event.EventEnvelope;
import com.waselflow.common.event.core.CoreEvents;
import com.waselflow.core.config.CoreTopics;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.testcontainers.kafka.KafkaContainer;

class OrderFlowIT extends CoreIntegrationTest {

    @Autowired
    KafkaContainer kafka;
    @Autowired
    CoreTopics topics;
    @Autowired
    ObjectMapper objectMapper;

    private final UUID tenant = UUID.randomUUID();

    @Test
    void draftConfirmFulfillPublishesEventsWithTotals() throws Exception {
        String customer = createCustomer(tenant, "Marrakech Foods", "002345678000012");
        String tea = createProduct(tenant, uniqueSku(), "19.99", "7");
        String box = createProduct(tenant, uniqueSku(), "100.00", "20");

        String orderId = createOrder(tenant, customer, """
                [{"productId":"%s","quantity":3,"discountPercent":12.5},{"productId":"%s","quantity":3}]
                """.formatted(tea, box));

        mvc.perform(get("/api/orders/" + orderId).with(staff(tenant)))
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.number").value(org.hamcrest.Matchers.matchesPattern("SO-\\d{4}-\\d{6}")))
                .andExpect(jsonPath("$.subtotal").value(352.47))
                .andExpect(jsonPath("$.taxTotal").value(63.67))
                .andExpect(jsonPath("$.total").value(416.14))
                .andExpect(jsonPath("$.lines[0].netAmount").value(52.47));

        mvc.perform(post("/api/orders/" + orderId + "/confirm").with(staff(tenant)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));

        mvc.perform(post("/api/orders/" + orderId + "/fulfill").with(staff(tenant)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FULFILLED"));

        List<EventEnvelope> events = readEvents(topics.orders(), orderId, 2);
        EventEnvelope confirmed = events.get(0);
        assertThat(confirmed.eventType()).isEqualTo(CoreEvents.ORDER_CONFIRMED);
        assertThat(confirmed.tenantId()).isEqualTo(tenant);
        CoreEvents.OrderConfirmed payload = confirmed.payloadAs(objectMapper, CoreEvents.OrderConfirmed.class);
        assertThat(payload.total()).isEqualByComparingTo("416.14");
        assertThat(payload.customer().ice()).isEqualTo("002345678000012");
        assertThat(payload.lines()).hasSize(2);
        assertThat(events.get(1).eventType()).isEqualTo(CoreEvents.ORDER_FULFILLED);
    }

    @Test
    void confirmedOrderCancellationNeedsManagerAndReason() throws Exception {
        String customer = createCustomer(tenant, "Fès Textiles", null);
        String product = createProduct(tenant, uniqueSku(), "50.00", "20");
        String orderId = createOrder(tenant, customer, "[{\"productId\":\"%s\",\"quantity\":2}]".formatted(product));
        mvc.perform(post("/api/orders/" + orderId + "/confirm").with(staff(tenant))).andExpect(status().isOk());

        mvc.perform(post("/api/orders/" + orderId + "/cancel").with(staff(tenant)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"x\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/orders/" + orderId + "/cancel").with(admin(tenant)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("cancel_reason_required"));
        mvc.perform(post("/api/orders/" + orderId + "/cancel").with(admin(tenant)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Client request\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        List<EventEnvelope> events = readEvents(topics.orders(), orderId, 2);
        assertThat(events.get(1).eventType()).isEqualTo(CoreEvents.ORDER_CANCELLED);
    }

    @Test
    void businessRulesAreEnforced() throws Exception {
        String customer = createCustomer(tenant, "Agadir Fish", null);
        String product = createProduct(tenant, uniqueSku(), "10.00", "10");
        String emptyOrder = createOrder(tenant, customer, "[]");

        mvc.perform(post("/api/orders/" + emptyOrder + "/confirm").with(staff(tenant)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("order_has_no_lines"));

        // stale version is a conflict
        mvc.perform(put("/api/orders/" + emptyOrder).with(staff(tenant)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customerId\":\"%s\",\"lines\":[{\"productId\":\"%s\",\"quantity\":1}],\"version\":99}"
                                .formatted(customer, product)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("concurrent_modification"));

        // inactive customer cannot get new orders
        mvc.perform(put("/api/customers/" + customer).with(admin(tenant)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"INDIVIDUAL\",\"name\":\"Agadir Fish\",\"active\":false}"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/orders").with(staff(tenant)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customerId\":\"%s\",\"lines\":[]}".formatted(customer)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("customer_inactive"));
    }

    @Test
    void orderNumbersAreSequentialPerTenant() throws Exception {
        UUID freshTenant = UUID.randomUUID();
        String customer = createCustomer(freshTenant, "Tanger Med Logistics", null);
        String first = createOrder(freshTenant, customer, "[]");
        String second = createOrder(freshTenant, customer, "[]");
        String n1 = com.jayway.jsonpath.JsonPath.read(mvc.perform(get("/api/orders/" + first).with(staff(freshTenant)))
                .andReturn().getResponse().getContentAsString(), "$.number");
        String n2 = com.jayway.jsonpath.JsonPath.read(mvc.perform(get("/api/orders/" + second).with(staff(freshTenant)))
                .andReturn().getResponse().getContentAsString(), "$.number");
        assertThat(n1).endsWith("-000001");
        assertThat(n2).endsWith("-000002");
    }

    @Test
    void catalogRulesAndRoles() throws Exception {
        String sku = uniqueSku();
        createProduct(tenant, sku, "5.00", "14");
        mvc.perform(post("/api/products").with(admin(tenant)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sku\":\"%s\",\"name\":\"Dup\",\"unitPrice\":1,\"vatRate\":20}"
                                .formatted(sku.toLowerCase())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("sku_already_exists"));
        mvc.perform(post("/api/products").with(admin(tenant)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sku\":\"%s\",\"name\":\"Bad VAT\",\"unitPrice\":1,\"vatRate\":19}"
                                .formatted(uniqueSku())))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("invalid_vat_rate"));
        mvc.perform(post("/api/products").with(staff(tenant)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sku\":\"%s\",\"name\":\"Staff\",\"unitPrice\":1,\"vatRate\":20}"
                                .formatted(uniqueSku())))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/customers").with(staff(tenant)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"COMPANY\",\"name\":\"\",\"ice\":\"123\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("validation_failed"));
        mvc.perform(get("/api/products").param("size", "500").param("sort", "nope").with(staff(tenant)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("invalid_sort"));
    }

    @Test
    void customerEventsArePublished() throws Exception {
        String customer = createCustomer(tenant, "Oujda Olive", null);
        List<EventEnvelope> events = readEvents(topics.customers(), customer, 1);
        assertThat(events.getFirst().eventType()).isEqualTo(CoreEvents.CUSTOMER_CREATED);
        assertThat(events.getFirst().payloadAs(objectMapper, CoreEvents.CustomerChanged.class).name())
                .isEqualTo("Oujda Olive");
    }

    private List<EventEnvelope> readEvents(String topic, String key, int expected) {
        Properties props = new Properties();
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, kafka.getBootstrapServers());
        props.put(ConsumerConfig.GROUP_ID_CONFIG, "it-" + UUID.randomUUID());
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        List<EventEnvelope> events = new ArrayList<>();
        try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(props)) {
            consumer.subscribe(List.of(topic));
            await().atMost(Duration.ofSeconds(30)).until(() -> {
                consumer.poll(Duration.ofMillis(300)).forEach(r -> {
                    if (key.equals(r.key())) {
                        events.add(EventEnvelope.fromJson(objectMapper, r.value()));
                    }
                });
                return events.size() >= expected;
            });
        }
        return events;
    }
}
