package com.medhead.api.adapter.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Enables background publication of transactionally stored reservation events. */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "medhead.outbox.publisher.enabled", havingValue = "true", matchIfMissing = true)
public class OutboxSchedulingConfiguration {
}
