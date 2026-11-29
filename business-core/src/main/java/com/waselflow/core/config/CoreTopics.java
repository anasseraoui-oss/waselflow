package com.waselflow.core.config;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Kafka topics business-core publishes to ({@code waselflow.topics.*}); see docs/MANUAL_SETUP.md.
 *
 * @param customers customer events (key = customerId)
 * @param orders    sales order events (key = orderId)
 */
@Validated
@ConfigurationProperties(prefix = "waselflow.topics")
public record CoreTopics(@NotBlank String customers, @NotBlank String orders) {
}
