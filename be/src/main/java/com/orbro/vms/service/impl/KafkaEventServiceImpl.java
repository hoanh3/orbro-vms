package com.orbro.vms.service.impl;

import com.orbro.vms.dto.CameraEventDTO;
import com.orbro.vms.service.KafkaEventService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

/**
 * Triển khai dịch vụ gửi sự kiện qua Kafka topic.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class KafkaEventServiceImpl implements KafkaEventService {

    private static final String TOPIC_CAMERA_EVENTS = "camera-events";
    private static final String TOPIC_CAMERA_ALERTS = "camera-alerts";

    private final KafkaTemplate<String, CameraEventDTO> kafkaTemplate;

    @Override
    public void sendCameraEvent(CameraEventDTO event) {
        try {
            kafkaTemplate.send(TOPIC_CAMERA_EVENTS, event.getCameraId(), event);
            log.debug("Kafka event sent [{}]: {} -> {}", TOPIC_CAMERA_EVENTS, event.getType(), event.getCameraId());
        } catch (Exception e) {
            log.warn("Kafka unavailable, event not sent: {} — {}", event.getType(), e.getMessage());
        }
    }

    @Override
    public void sendCameraAlert(CameraEventDTO event) {
        try {
            kafkaTemplate.send(TOPIC_CAMERA_ALERTS, event.getCameraId(), event);
            log.debug("Kafka alert sent [{}]: {} -> {}", TOPIC_CAMERA_ALERTS, event.getType(), event.getCameraId());
        } catch (Exception e) {
            log.warn("Kafka unavailable, alert not sent: {} — {}", event.getType(), e.getMessage());
        }
    }
}
