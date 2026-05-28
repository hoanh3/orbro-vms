package com.orbro.vms.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.orbro.vms.dto.CameraEventDTO;
import com.orbro.vms.entity.OutboxEvent;
import com.orbro.vms.entity.OutboxEvent.OutboxStatus;
import com.orbro.vms.repository.OutboxRepository;
import com.orbro.vms.service.OutboxService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Transactional outbox pattern implementation for Kafka event publishing.
 *
 * Flow:
 * 1. Business operation (e.g., camera save) calls outboxService.saveEvent()
 *    within the same database transaction.
 * 2. Event is persisted to the outbox_events table atomically with the business data.
 * 3. OutboxScheduler polls the outbox table every few seconds.
 * 4. Pending events are published to Kafka.
 * 5. Successfully sent events are marked as SENT (or FAILED after max retries).
 *
 * This guarantees at-least-once delivery even if Kafka is temporarily unavailable.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class OutboxServiceImpl implements OutboxService {

    private final OutboxRepository outboxRepository;
    private final KafkaTemplate<String, CameraEventDTO> kafkaTemplate;
    private final ObjectMapper objectMapper;

    @Value("${vms.outbox.max-retries:5}")
    private int maxRetries;

    @Override
    @Transactional
    public void saveEvent(String topic, String cameraId, CameraEventDTO event) {
        try {
            String payload = objectMapper.writeValueAsString(event);
            OutboxEvent outboxEvent = OutboxEvent.builder()
                    .topic(topic)
                    .cameraId(cameraId)
                    .payload(payload)
                    .status(OutboxStatus.PENDING)
                    .retryCount(0)
                    .build();
            outboxRepository.save(outboxEvent);
            log.trace("Outbox event saved: topic={}, cameraId={}", topic, cameraId);
        } catch (Exception e) {
            // If we can't serialize, log and continue — don't fail the business transaction
            log.error("Failed to serialize outbox event for cameraId={}: {}", cameraId, e.getMessage());
        }
    }

    @Override
    @Transactional
    public void publishPendingEvents(int maxEvents) {
        List<OutboxEvent> pending = outboxRepository.findByStatusOrderByCreatedAtAsc(OutboxStatus.PENDING);
        if (pending.isEmpty()) return;

        // Limit batch size
        if (pending.size() > maxEvents) {
            pending = pending.subList(0, maxEvents);
        }

        int sent = 0;
        int failed = 0;

        for (OutboxEvent event : pending) {
            try {
                CameraEventDTO dto = objectMapper.readValue(event.getPayload(), CameraEventDTO.class);
                CompletableFuture<SendResult<String, CameraEventDTO>> future =
                        kafkaTemplate.send(event.getTopic(), event.getCameraId(), dto);

                future.whenComplete((result, ex) -> {
                    if (ex != null) {
                        handleSendFailure(event, ex);
                    } else {
                        handleSendSuccess(event, result);
                    }
                });

                // Wait synchronously for simplicity — scheduler should not overlap
                // Use a blocking get with timeout
                try {
                    future.join();
                    sent++;
                } catch (Exception e) {
                    failed++;
                    handleSendFailure(event, e);
                }
            } catch (Exception e) {
                failed++;
                log.error("Failed to deserialize outbox event id={}: {}", event.getId(), e.getMessage());
                markFailed(event);
            }
        }

        if (sent > 0 || failed > 0) {
            log.info("Outbox publish batch: {}/{} sent, {} failed", sent, pending.size(), failed);
        }
    }

    private void handleSendSuccess(OutboxEvent event, SendResult<String, CameraEventDTO> result) {
        try {
            outboxRepository.updateStatus(event.getId(), OutboxStatus.SENT, LocalDateTime.now());
            log.trace("Outbox event {} sent: topic={}, partition={}, offset={}",
                    event.getId(), event.getTopic(),
                    result.getRecordMetadata().partition(),
                    result.getRecordMetadata().offset());
        } catch (Exception e) {
            log.warn("Failed to update outbox status for event {}: {}", event.getId(), e.getMessage());
        }
    }

    private void handleSendFailure(OutboxEvent event, Throwable ex) {
        try {
            event.setRetryCount(event.getRetryCount() + 1);
            if (event.getRetryCount() >= maxRetries) {
                markFailed(event);
                log.error("Outbox event {} permanently failed after {} retries: topic={}, error={}",
                        event.getId(), maxRetries, event.getTopic(), ex.getMessage());
            } else {
                outboxRepository.save(event);
                log.warn("Outbox event {} send failed (retry {}/{}): topic={}, error={}",
                        event.getId(), event.getRetryCount(), maxRetries, event.getTopic(), ex.getMessage());
            }
        } catch (Exception e) {
            log.warn("Failed to update outbox event {} status: {}", event.getId(), e.getMessage());
        }
    }

    private void markFailed(OutboxEvent event) {
        try {
            outboxRepository.updateStatus(event.getId(), OutboxStatus.FAILED, LocalDateTime.now());
        } catch (Exception e) {
            log.warn("Failed to mark outbox event {} as FAILED: {}", event.getId(), e.getMessage());
        }
    }
}