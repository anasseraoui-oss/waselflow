package com.waselflow.common.inbox;

import com.waselflow.common.event.EventEnvelope;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Idempotent consumption: a consumer records each event id in {@code inbox_message} in the same
 * transaction as the effect of handling it. Redelivered events are then skipped.
 *
 * <pre>{@code
 * @Transactional
 * void on(EventEnvelope e) {
 *     if (!inbox.tryMarkProcessed("finance.invoicing", e)) return;  // already handled
 *     ... business effect ...
 * }
 * }</pre>
 */
public class InboxService {

    private final JdbcTemplate jdbc;

    public InboxService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** @return true if this is the first time {@code consumer} sees the event */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean tryMarkProcessed(String consumer, EventEnvelope event) {
        int inserted = jdbc.update("""
                INSERT INTO inbox_message (consumer, event_id, tenant_id, event_type)
                VALUES (?, ?, ?, ?)
                ON CONFLICT (consumer, event_id) DO NOTHING
                """, consumer, event.eventId(), event.tenantId(), event.eventType());
        return inserted == 1;
    }
}
