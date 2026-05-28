package com.orbro.vms.scheduler;

import com.orbro.vms.service.OutboxService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Polls the outbox_events table and publishes pending events to Kafka.
 * Uses the transactional outbox pattern for at-least-once delivery guarantee.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class OutboxScheduler {

    private final OutboxService outboxService;

    @Value("${vms.outbox.batch-size:100}")
    private int batchSize;

    @Scheduled(fixedDelayString = "${vms.outbox.poll-interval-ms:5000}")
    public void processOutbox() {
        try {
            outboxService.publishPendingEvents(batchSize);
        } catch (Exception e) {
            log.error("Outbox scheduler error: {}", e.getMessage());
        }
    }
}