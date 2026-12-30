package com.medhead.api.adapter.out.postgres;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Publishes durable outbox rows to Kafka and marks them only after broker acknowledgement. */
@Component
@ConditionalOnProperty(name = "medhead.outbox.publisher.enabled", havingValue = "true", matchIfMissing = true)
public class KafkaOutboxPublisher {

    private static final Logger LOGGER = LoggerFactory.getLogger(KafkaOutboxPublisher.class);
    private static final int BATCH_SIZE = 20;
    private static final long SEND_TIMEOUT_SECONDS = 2;

    private final JdbcTemplate jdbcTemplate;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final TransactionTemplate transactionTemplate;
    private final String topic;

    /** Creates a publisher with bounded batches and broker acknowledgements. */
    public KafkaOutboxPublisher(
            JdbcTemplate jdbcTemplate,
            KafkaTemplate<String, String> kafkaTemplate,
            PlatformTransactionManager transactionManager,
            @Value("${medhead.outbox.publisher.topic}") String topic) {
        this.jdbcTemplate = jdbcTemplate;
        this.kafkaTemplate = kafkaTemplate;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.topic = topic;
    }

    /** Attempts to publish pending events; a failed send leaves the batch available for retry. */
    @Scheduled(fixedDelayString = "${medhead.outbox.publisher.poll-delay-ms:1000}")
    public void publishPendingEvents() {
        try {
            transactionTemplate.executeWithoutResult(status -> publishLockedBatch());
        } catch (RuntimeException publishFailure) {
            LOGGER.warn("Reservation outbox publish failed; events remain pending ({})",
                    publishFailure.getClass().getSimpleName());
        }
    }

    private void publishLockedBatch() {
        List<OutboxEvent> events = jdbcTemplate.query("""
                SELECT event_id, payload::text AS payload
                  FROM reservation_outbox
                 WHERE published_at IS NULL
                 ORDER BY created_at, event_id
                 LIMIT ?
                 FOR UPDATE SKIP LOCKED
                """, (row, rowNumber) -> new OutboxEvent(
                        row.getObject("event_id", UUID.class), row.getString("payload")), BATCH_SIZE);
        for (OutboxEvent event : events) {
            try {
                kafkaTemplate.send(topic, event.eventId().toString(), event.payload())
                        .get(SEND_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Kafka outbox send was interrupted", interrupted);
            } catch (Exception sendFailure) {
                throw new IllegalStateException("Kafka outbox send failed", sendFailure);
            }
            jdbcTemplate.update("UPDATE reservation_outbox SET published_at = CURRENT_TIMESTAMP WHERE event_id = ?",
                    event.eventId());
        }
    }

    private record OutboxEvent(UUID eventId, String payload) {
    }
}
