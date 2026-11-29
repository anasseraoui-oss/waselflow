package com.waselflow.common.event;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.UUID;

/**
 * The JSON message written to Kafka for every event. Consumers use {@code eventId} for
 * idempotency (inbox) and {@code tenantId} as the tenant of the work they do.
 */
public record EventEnvelope(
        UUID eventId,
        String eventType,
        int eventVersion,
        UUID tenantId,
        String aggregateType,
        UUID aggregateId,
        Instant occurredAt,
        JsonNode payload) {

    public <T> T payloadAs(ObjectMapper objectMapper, Class<T> type) {
        try {
            return objectMapper.treeToValue(payload, type);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Cannot read payload of " + eventType + " " + eventId, e);
        }
    }

    public static EventEnvelope fromJson(ObjectMapper objectMapper, String json) {
        try {
            return objectMapper.readValue(json, EventEnvelope.class);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Not a valid event envelope", e);
        }
    }
}
