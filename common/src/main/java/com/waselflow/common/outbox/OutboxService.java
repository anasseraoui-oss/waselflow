package com.waselflow.common.outbox;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.waselflow.common.event.EventEnvelope;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Transactional outbox: events are written to {@code outbox_event} in the same transaction as
 * the business change, then {@link OutboxPublisher} sends them to Kafka. An event therefore
 * exists if and only if the change committed.
 */
public class OutboxService {

    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public OutboxService(JdbcTemplate jdbc, ObjectMapper objectMapper, Clock clock) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    /**
     * Appends an event; must run inside the transaction of the business change.
     *
     * @return the event id
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public UUID append(UUID tenantId, String topic, String aggregateType, UUID aggregateId,
                       String eventType, Object payload) {
        Objects.requireNonNull(tenantId, "tenantId");
        Objects.requireNonNull(topic, "topic");
        Objects.requireNonNull(aggregateId, "aggregateId");
        UUID eventId = UUID.randomUUID();
        Instant now = clock.instant();
        EventEnvelope envelope = new EventEnvelope(eventId, eventType, 1, tenantId, aggregateType, aggregateId,
                now, objectMapper.valueToTree(payload));
        String json;
        try {
            json = objectMapper.writeValueAsString(envelope);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Cannot serialize event " + eventType, e);
        }
        jdbc.update("""
                INSERT INTO outbox_event (id, tenant_id, topic, message_key, event_type, payload, created_at)
                VALUES (?, ?, ?, ?, ?, ?::jsonb, ?)
                """, eventId, tenantId, topic, aggregateId.toString(), eventType, json, Timestamp.from(now));
        return eventId;
    }
}
