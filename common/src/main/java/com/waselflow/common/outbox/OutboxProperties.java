package com.waselflow.common.outbox;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Outbox publisher settings ({@code waselflow.outbox.*}).
 *
 * @param enabled     run the publisher in this instance
 * @param batchSize   events claimed per transaction
 * @param sendTimeout max wait for a Kafka acknowledgement
 * @param retention   how long published events are kept before cleanup
 */
@ConfigurationProperties(prefix = "waselflow.outbox")
public record OutboxProperties(
        @DefaultValue("true") boolean enabled,
        @DefaultValue("100") int batchSize,
        @DefaultValue("10s") Duration sendTimeout,
        @DefaultValue("7d") Duration retention) {
}
