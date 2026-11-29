package com.waselflow.core.order;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Per-tenant, per-year order numbers: {@code SO-2026-000001}. The counter row is incremented
 * atomically with an upsert, so concurrent requests never get the same number.
 */
@Component
public class OrderNumberGenerator {

    static final ZoneId BUSINESS_ZONE = ZoneId.of("Africa/Casablanca");

    private final JdbcTemplate jdbc;
    private final Clock clock;

    public OrderNumberGenerator(JdbcTemplate jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public String next(UUID tenantId) {
        int year = LocalDate.now(clock.withZone(BUSINESS_ZONE)).getYear();
        Long value = jdbc.queryForObject("""
                INSERT INTO document_sequence (tenant_id, name, period, last_value)
                VALUES (?, 'SO', ?, 1)
                ON CONFLICT (tenant_id, name, period)
                DO UPDATE SET last_value = document_sequence.last_value + 1
                RETURNING last_value
                """, Long.class, tenantId, year);
        return format(year, value);
    }

    static String format(int year, long value) {
        return "SO-%d-%06d".formatted(year, value);
    }
}
