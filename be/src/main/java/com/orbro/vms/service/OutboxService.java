package com.orbro.vms.service;

import com.orbro.vms.dto.CameraEventDTO;

/**
 * Service for transactional outbox pattern.
 * Events are persisted to DB first, then published to Kafka by OutboxScheduler.
 * This guarantees at-least-once delivery even if Kafka is temporarily unavailable.
 */
public interface OutboxService {

    /**
     * Save a camera event to the outbox table.
     * Call this within the same transaction as the business operation
     * (e.g., camera save). The event is committed to DB atomically.
     *
     * @param topic Kafka topic name
     * @param cameraId camera code (used as partition key)
     * @param event the event payload
     */
    void saveEvent(String topic, String cameraId, CameraEventDTO event);

    /**
     * Publish pending outbox events to Kafka.
     * Called by OutboxScheduler. Events are sent with at-least-once guarantee.
     *
     * @param maxEvents maximum events to process per run
     */
    void publishPendingEvents(int maxEvents);
}