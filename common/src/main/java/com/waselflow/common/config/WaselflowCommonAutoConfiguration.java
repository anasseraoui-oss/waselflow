package com.waselflow.common.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.waselflow.common.inbox.InboxService;
import com.waselflow.common.outbox.OutboxProperties;
import com.waselflow.common.outbox.OutboxPublisher;
import com.waselflow.common.outbox.OutboxService;
import com.waselflow.common.web.GlobalExceptionHandler;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import java.time.Clock;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.kafka.KafkaConnectionDetails;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.autoconfigure.jdbc.JdbcTemplateAutoConfiguration;
import org.springframework.boot.autoconfigure.kafka.KafkaAutoConfiguration;
import org.springframework.boot.autoconfigure.transaction.TransactionAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.transaction.support.TransactionTemplate;

/** Wires the shared building blocks into every servlet service that depends on {@code common}. */
@AutoConfiguration(after = {JdbcTemplateAutoConfiguration.class, KafkaAutoConfiguration.class,
        TransactionAutoConfiguration.class})
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@EnableConfigurationProperties(OutboxProperties.class)
@EnableScheduling
public class WaselflowCommonAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    @ConditionalOnMissingBean
    public GlobalExceptionHandler globalExceptionHandler() {
        return new GlobalExceptionHandler();
    }

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnBean(JdbcTemplate.class)
    public OutboxService outboxService(JdbcTemplate jdbc, ObjectMapper objectMapper, Clock clock) {
        return new OutboxService(jdbc, objectMapper, clock);
    }

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnBean(JdbcTemplate.class)
    public InboxService inboxService(JdbcTemplate jdbc) {
        return new InboxService(jdbc);
    }

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnBean({JdbcTemplate.class, KafkaTemplate.class, TransactionTemplate.class})
    @ConditionalOnProperty(prefix = "waselflow.outbox", name = "enabled", havingValue = "true", matchIfMissing = true)
    public OutboxPublisher outboxPublisher(JdbcTemplate jdbc, KafkaTemplate<String, String> kafka,
                                           TransactionTemplate tx, OutboxProperties properties, Clock clock,
                                           KafkaConnectionDetails kafkaConnection) {
        List<String> servers = kafkaConnection.getBootstrapServers();
        if (servers == null || servers.stream().allMatch(s -> s == null || s.isBlank())) {
            throw new IllegalStateException("KAFKA_BOOTSTRAP_SERVERS (spring.kafka.bootstrap-servers) must be set "
                    + "(see docs/MANUAL_SETUP.md)");
        }
        return new OutboxPublisher(jdbc, kafka, tx, properties, clock);
    }

    @Bean
    @ConditionalOnMissingBean
    public OpenAPI waselflowOpenApi(@Value("${spring.application.name:waselflow}") String applicationName) {
        return new OpenAPI()
                .info(new Info().title(applicationName + " API").version("v1")
                        .description("All endpoints require a Keycloak bearer token carrying tenant_id and roles."))
                .components(new Components().addSecuritySchemes("bearer-jwt",
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("bearer-jwt"));
    }
}
