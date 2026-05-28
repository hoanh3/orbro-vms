package com.orbro.vms.kafka;

import com.orbro.vms.dto.CameraEventDTO;
import com.orbro.vms.websocket.MonitoringWebSocketHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Kafka Consumer lắng nghe sự kiện camera từ topic "camera-events".
 * Khi nhận được sự kiện, đẩy trực tiếp tới tất cả WebSocket client
 * để frontend cập nhật trạng thái real-time trên Grid/Sidebar.
 *
 * Error handling: Malformed messages are retried 2 times then sent to DLQ
 * (camera-events.DLT / camera-alerts.DLT) via DefaultErrorHandler in KafkaConfig.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class CameraEventConsumer {

    private final MonitoringWebSocketHandler webSocketHandler;

    @KafkaListener(topics = "camera-events", groupId = "vms-backend")
    public void onCameraEvent(CameraEventDTO event) {
        if (event == null || event.getCameraId() == null || event.getCameraId().isBlank()) {
            log.warn("Received null or malformed camera event (missing cameraId), skipping");
            return;
        }
        log.info("Kafka consumed camera event: type={}, cameraId={}", event.getType(), event.getCameraId());
        webSocketHandler.broadcastCameraEvent(event);
    }

    @KafkaListener(topics = "camera-alerts", groupId = "vms-backend")
    public void onCameraAlert(CameraEventDTO event) {
        if (event == null || event.getCameraId() == null || event.getCameraId().isBlank()) {
            log.warn("Received null or malformed camera alert (missing cameraId), skipping");
            return;
        }
        log.warn("Kafka consumed ALERT: type={}, cameraId={}, message={}",
                event.getType(), event.getCameraId(), event.getMessage());
        webSocketHandler.broadcastCameraEvent(event);

        // TODO: Gửi cảnh báo ra kênh ngoài (Telegram, Webhook, Email)
    }
}