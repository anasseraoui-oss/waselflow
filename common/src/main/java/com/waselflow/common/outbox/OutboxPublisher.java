package com.waselflow.common.outbox;

import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Polls {@code outbox_event} and sends pending events to Kafka in insertion order.
 *
 * <p>Rows are claimed with {@code FOR UPDATE SKIP LOCKED}, so several instances of a service can
 * run the publisher safely. A failed send stops the batch (keeping per-aggregate order) and is
 * retried on the next poll. Delivery is at-least-once; consumers deduplicate with the inbox.
 */
public class OutboxPublisher {

    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);

    private final JdbcTemplate jdbc;
    private final KafkaTemplate<String, String> kafka;
    private final TransactionTemplate tx;
    private final OutboxProperties properties;
    private final Clock clock;

    public OutboxPublisher(JdbcTemplate jdbc, KafkaTemplate<String, String> kafka, TransactionTemplate tx,
                           OutboxProperties properties, Clock clock) {
        this.jdbc = jdbc;
        this.kafka = kafka;
        this.tx = tx;
        this.properties = properties;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${waselflow.outbox.poll-interval-ms:1000}",
            initialDelayString = "${waselflow.outbox.poll-interval-ms:1000}")
    public void publishPending() {
        int published;
        do {
            Integer result = tx.execute(status -> publishBatch());
            published = result == null ? 0 : result;
        } while (published == properties.batchSize());
    }

    /** Sends one batch; returns the number of events published (a failure ends the batch early). */
    int publishBatch() {
        List<Row> rows = jdbc.query("""
                SELECT id, tenant_id, topic, message_key, event_type, payload::text AS payload
                FROM outbox_event
                WHERE published_at IS NULL
                ORDER BY seq
                LIMIT ?
                FOR UPDATE SKIP LOCKED
                """, (rs, i) -> new Row(rs.getObject("id", UUID.class), rs.getObject("tenant_id", UUID.class),
                rs.getString("topic"), rs.getString("message_key"), rs.getString("event_type"),
                rs.getString("payload")), properties.batchSize());

        int published = 0;
        for (Row row : rows) {
            try {
                send(row);
                jdbc.update("UPDATE outbox_event SET published_at = ?, last_error = NULL WHERE id = ?",
                        Timestamp.from(clock.instant()), row.id());
                published++;
            } catch (Exception e) {
                if (e instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }
                String error = rootMessage(e);
                log.warn("Outbox publish failed for event {} ({} -> {}): {}", row.id(), row.eventType(),
                        row.topic(), error);
                jdbc.update("UPDATE outbox_event SET attempts = attempts + 1, last_error = ? WHERE id = ?",
                        truncate(error), row.id());
                return published;
            }
        }
        return published;
    }

    /** Deletes published events older than the retention period (daily at 03:15). */
    @Scheduled(cron = "${waselflow.outbox.cleanup-cron:0 15 3 * * *}")
    public void deletePublished() {
        Duration retention = properties.retention();
        int deleted = jdbc.update("DELETE FROM outbox_event WHERE published_at < ?",
                Timestamp.from(clock.instant().minus(retention)));
        if (deleted > 0) {
            log.info("Deleted {} published outbox events older than {}", deleted, retention);
        }
    }

    private void send(Row row) throws InterruptedException, ExecutionException, TimeoutException {
        ProducerRecord<String, String> record = new ProducerRecord<>(row.topic(), row.messageKey(), row.payload());
        record.headers().add("eventId", row.id().toString().getBytes(StandardCharsets.UTF_8));
        record.headers().add("eventType", row.eventType().getBytes(StandardCharsets.UTF_8));
        record.headers().add("tenantId", row.tenantId().toString().getBytes(StandardCharsets.UTF_8));
        kafka.send(record).get(properties.sendTimeout().toMillis(), TimeUnit.MILLISECONDS);
    }

    private static String rootMessage(Throwable e) {
        Throwable root = e;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        return root.getClass().getSimpleName() + ": " + root.getMessage();
    }

    private static String truncate(String s) {
        return s.length() > 2000 ? s.substring(0, 2000) : s;
    }

    private record Row(UUID id, UUID tenantId, String topic, String messageKey, String eventType, String payload) {
    }
}
