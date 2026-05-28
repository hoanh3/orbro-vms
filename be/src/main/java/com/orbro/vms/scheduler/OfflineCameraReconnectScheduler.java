package com.orbro.vms.scheduler;

import com.orbro.vms.constants.CameraStatus;
import com.orbro.vms.constants.WarningSeverity;
import com.orbro.vms.constants.WarningType;
import com.orbro.vms.dto.CameraEventDTO;
import com.orbro.vms.entity.Camera;
import com.orbro.vms.entity.CameraLog;
import com.orbro.vms.repository.CameraLogRepository;
import com.orbro.vms.repository.CameraRepository;
import com.orbro.vms.repository.WarningRepository;
import com.orbro.vms.service.OutboxService;
import com.orbro.vms.service.StreamService;
import com.orbro.vms.service.WarningService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class OfflineCameraReconnectScheduler {

    private final CameraRepository cameraRepository;
    private final CameraLogRepository cameraLogRepository;
    private final WarningRepository warningRepository;
    private final StreamService streamService;
    private final WarningService warningService;
    private final OutboxService outboxService;

    private static final String TOPIC_CAMERA_ALERTS = "camera-alerts";

    @Value("${vms.reconnect.offline-max-attempts:10}")
    private int maxAttempts;

    @Value("${vms.reconnect.offline-backoff-multiplier:2}")
    private int backoffMultiplier;

    @Value("${vms.reconnect.warning-threshold:2}")
    private int warningThreshold;

    @Scheduled(fixedRateString = "${vms.reconnect.offline-interval:300000}", initialDelayString = "${vms.reconnect.offline-initial-delay:60000}")
    @Transactional
    public void reconnectOfflineCameras() {
        List<Camera> offlineCameras = cameraRepository.findByStatusAndIsActiveTrue(CameraStatus.OFF);

        if (offlineCameras.isEmpty()) {
            return;
        }

        log.info("Scheduled reconnect: found {} offline cameras", offlineCameras.size());

        int success = 0;
        int failed = 0;
        int skippedBackoff = 0;
        int skippedMaxAttempts = 0;

        for (Camera camera : offlineCameras) {
            int attempts = camera.getOfflineReconnectAttempts();

            // Skip if max attempts reached — permanent failure
            if (attempts >= maxAttempts) {
                skippedMaxAttempts++;
                continue;
            }

            if (attempts >= warningThreshold) {
                boolean alreadyWarned = !warningRepository
                        .findByCameraIdAndWarningTypeAndIsActiveTrueAndAcknowledgedFalse(
                                camera.getCode(), WarningType.RECONNECT_FAILED)
                        .isEmpty();

                if (!alreadyWarned) {
                    // Create CRITICAL warning — approaching max reconnect attempts
                    String message = String.format(
                            "Camera '%s' đã thử kết nối lại tự động %d/%d lần nhưng không thành công. " +
                                    "Nguyên nhân có thể do nguồn RTSP không khả dụng hoặc mạng gặp sự cố. " +
                                    "Vui lòng kiểm tra nguồn camera hoặc kết nối thủ công.",
                            camera.getName(), attempts, maxAttempts);

                    warningService.createWarning(
                            camera.getCode(),
                            WarningType.RECONNECT_FAILED,
                            WarningSeverity.CRITICAL,
                            message
                    );

                    CameraEventDTO alertEvent = CameraEventDTO.reconnectFailed(
                            camera.getCode(),
                            camera.getName(),
                            attempts,
                            maxAttempts
                    );
                    outboxService.saveEvent(TOPIC_CAMERA_ALERTS, camera.getCode(), alertEvent);

                }
            }

            // Check backoff window — skip if still in backoff period
            LocalDateTime lastAttempt = camera.getLastOfflineReconnect();
            if (lastAttempt != null) {
                long backoffMinutes = (long) Math.pow(backoffMultiplier, attempts);
                long minutesSince = Duration.between(lastAttempt, LocalDateTime.now()).toMinutes();
                if (minutesSince < backoffMinutes) {
                    skippedBackoff++;
                    continue;
                }
            }

            // Attempt reconnection
            camera.setOfflineReconnectAttempts(attempts + 1);
            camera.setLastOfflineReconnect(LocalDateTime.now());
            camera.setStatus(CameraStatus.WARN);
            camera.setRecon(1);
            cameraRepository.save(camera);

            addLog(camera.getCode(), String.format("Tự động thử kết nối lại — Lần #%d", attempts + 1));
            log.info("Attempting auto-reconnect for offline camera {}: attempt {}/{}",
                    camera.getCode(), attempts + 1, maxAttempts);

            try {
                streamService.startStream(
                        camera.getCode(),
                        camera.getRtspUrl(),
                        camera.getResolution().getValue(),
                        camera.getFps()
                );
                // Success — reset attempt counter
                camera.setOfflineReconnectAttempts(0);
                camera.setLastOfflineReconnect(null);
                cameraRepository.save(camera);
                success++;
            } catch (Exception e) {
                failed++;
                log.warn("Failed to reconnect offline camera {} (attempt {}/{}): {}",
                        camera.getCode(), attempts + 1, maxAttempts, e.getMessage());
            }
        }

        int total = offlineCameras.size();
        log.info("Scheduled reconnect completed: {}/{} succeeded, {} failed, {} skipped (backoff), {} skipped (max attempts)",
                success, total, failed, skippedBackoff, skippedMaxAttempts);
    }

    private void addLog(String cameraId, String message) {
        CameraLog logEntry = CameraLog.builder()
                .cameraId(cameraId)
                .timestamp(LocalDateTime.now())
                .message(message)
                .build();
        cameraLogRepository.save(logEntry);
    }
}