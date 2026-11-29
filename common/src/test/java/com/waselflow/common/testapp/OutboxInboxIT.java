package com.waselflow.common.testapp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.waselflow.common.event.EventEnvelope;
import com.waselflow.common.inbox.InboxService;
import com.waselflow.common.outbox.OutboxService;
import com.waselflow.common.test.TestcontainersConfiguration;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.kafka.KafkaContainer;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class OutboxInboxIT {

    @Autowired
    OutboxService outbox;
    @Autowired
    InboxService inbox;
    @Autowired
    TransactionTemplate tx;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    ObjectMapper objectMapper;
    @Autowired
    KafkaContainer kafka;

    @Test
    void committedEventIsPublishedToKafkaWithEnvelope() {
        String topic = "test.outbox." + UUID.randomUUID();
        UUID tenant = UUID.randomUUID();
        UUID aggregate = UUID.randomUUID();

        UUID eventId = tx.execute(s -> outbox.append(tenant, topic, "Thing", aggregate, "ThingHappened",
                Map.of("amount", "12.50")));

        try (KafkaConsumer<String, String> consumer = consumer()) {
            consumer.subscribe(List.of(topic));
            List<ConsumerRecord<String, String>> received = new ArrayList<>();
            await().atMost(Duration.ofSeconds(30)).until(() -> {
                consumer.poll(Duration.ofMillis(300)).forEach(received::add);
                return !received.isEmpty();
            });
            ConsumerRecord<String, String> record = received.getFirst();
            assertThat(record.key()).isEqualTo(aggregate.toString());
            EventEnvelope envelope = EventEnvelope.fromJson(objectMapper, record.value());
            assertThat(envelope.eventId()).isEqualTo(eventId);
            assertThat(envelope.tenantId()).isEqualTo(tenant);
            assertThat(envelope.eventType()).isEqualTo("ThingHappened");
            assertThat(envelope.payload().get("amount").asText()).isEqualTo("12.50");
        }

        await().atMost(Duration.ofSeconds(10)).until(() -> jdbc.queryForObject(
                "SELECT published_at IS NOT NULL FROM outbox_event WHERE id = ?", Boolean.class, eventId));
    }

    @Test
    void rolledBackChangeLeavesNoEvent() {
        UUID aggregate = UUID.randomUUID();
        tx.executeWithoutResult(s -> {
            outbox.append(UUID.randomUUID(), "test.rollback", "Thing", aggregate, "ThingHappened", Map.of());
            s.setRollbackOnly();
        });
        assertThat(jdbc.queryForObject("SELECT count(*) FROM outbox_event WHERE message_key = ?", Integer.class,
                aggregate.toString())).isZero();
    }

    @Test
    void appendOutsideTransactionIsRejected() {
        org.assertj.core.api.Assertions.assertThatThrownBy(() ->
                        outbox.append(UUID.randomUUID(), "t", "Thing", UUID.randomUUID(), "X", Map.of()))
                .isInstanceOf(IllegalTransactionStateException.class);
    }

    @Test
    void inboxDeduplicatesPerConsumer() {
        EventEnvelope event = new EventEnvelope(UUID.randomUUID(), "ThingHappened", 1, UUID.randomUUID(), "Thing",
                UUID.randomUUID(), java.time.Instant.now(), objectMapper.createObjectNode());

        Boolean first = tx.execute(s -> inbox.tryMarkProcessed("consumer-a", event));
        Boolean duplicate = tx.execute(s -> inbox.tryMarkProcessed("consumer-a", event));
        Boolean otherConsumer = tx.execute(s -> inbox.tryMarkProcessed("consumer-b", event));
        assertThat(first).isTrue();
        assertThat(duplicate).isFalse();
        assertThat(otherConsumer).isTrue();
    }

    private KafkaConsumer<String, String> consumer() {
        Properties props = new Properties();
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, kafka.getBootstrapServers());
        props.put(ConsumerConfig.GROUP_ID_CONFIG, "it-" + UUID.randomUUID());
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        return new KafkaConsumer<>(props);
    }
}
