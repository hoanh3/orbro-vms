package com.orbro.vms.service.impl;

import com.orbro.vms.dto.*;
import com.orbro.vms.entity.Camera;
import com.orbro.vms.entity.CameraLog;
import com.orbro.vms.constants.CameraStatus;
import com.orbro.vms.constants.CameraResolution;
import com.orbro.vms.constants.WarningSeverity;
import com.orbro.vms.constants.WarningType;
import com.orbro.vms.repository.CameraLogRepository;
import com.orbro.vms.repository.CameraRepository;
import com.orbro.vms.repository.WarningRepository;
import com.orbro.vms.service.CameraService;
import com.orbro.vms.service.OutboxService;
import com.orbro.vms.service.StreamService;
import com.orbro.vms.service.WarningService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

@Service
@RequiredArgsConstructor
@Slf4j
public class CameraServiceImpl implements CameraService {

    private final CameraRepository cameraRepository;
    private final CameraLogRepository cameraLogRepository;
    private final WarningRepository warningRepository;
    private final OutboxService outboxService;
    private final StreamService streamService;
    private final WarningService warningService;

    private static final String TOPIC_CAMERA_EVENTS = "camera-events";
    private static final String TOPIC_CAMERA_ALERTS = "camera-alerts";

    @Value("${vms.stream.gateway-url:http://localhost:8554}")
    private String streamBaseUrl;

    @Value("${vms.stream.latency-threshold-ms:2000}")
    private int latencyThresholdMs;

    private final AtomicInteger idCounter = new AtomicInteger(0);

    @Override
    @Cacheable(value = "cameras")
    public List<CameraDTO> getAllCameras() {
        log.debug("Fetching all active cameras from database");
        return cameraRepository.findByIsActiveTrue().stream()
                .map(cam -> CameraDTO.fromEntity(cam, streamBaseUrl))
                .toList();
    }

    @Override
    @Cacheable(value = "camera-detail", key = "#id")
    public CameraDTO getCameraById(String id) {
        Camera camera = findCameraOrThrow(id);
        return CameraDTO.fromEntity(camera, streamBaseUrl);
    }

    @Override
    @Transactional
    @CacheEvict(value = "cameras", allEntries = true)
    public CameraDTO createCamera(CameraRegisterRequest request) {
        String newCode = generateNextId();

        Camera camera = Camera.builder()
                .code(newCode)
                .name(request.getName())
                .status(CameraStatus.WARN)
                .fps(request.getFps() != null ? request.getFps() : 15)
                .lat(0)
                .recon(0)
                .startedAt(LocalDateTime.now())
                .resolution(request.getResolution() != null ? CameraResolution.fromValue(request.getResolution()) : CameraResolution.RES_1080P)
                .location(request.getLocation())
                .rtspUrl(request.getRtspUrl())
                .isActive(true)
                .build();

        cameraRepository.save(camera);
        log.info("Camera registered: {} - {}", newCode, request.getName());

        addLog(newCode, "Camera đã được đăng ký vào hệ thống");
        addLog(newCode, "Đang thiết lập kết nối RTSP...");

        // Khởi chạy tiến trình stream cho camera mới
        try {
            streamService.startStream(newCode, request.getRtspUrl(), request.getResolution(), request.getFps() != null ? request.getFps() : 15);
        } catch (Exception e) {
            log.error("Failed to start stream process for camera {}: {}", newCode, e.getMessage());
        }

        CameraDTO dto = CameraDTO.fromEntity(camera, streamBaseUrl);
        CameraEventDTO addedEvent = CameraEventDTO.cameraAdded(dto);
        outboxService.saveEvent(TOPIC_CAMERA_EVENTS, dto.getId(), addedEvent);

        return dto;
    }

    @Override
    @Transactional
    @CacheEvict(value = {"cameras", "camera-detail"}, allEntries = true)
    public CameraDTO updateCamera(String id, CameraUpdateRequest request) {
        Camera camera = findCameraOrThrow(id);
        boolean streamConfigChanged = false;

        if (request.getName() != null) {
            camera.setName(request.getName());
        }
        if (request.getFps() != null) {
            camera.setFps(request.getFps());
            streamConfigChanged = true;
            addLog(id, "FPS đã được thay đổi thành " + request.getFps());
        }
        if (request.getResolution() != null) {
            camera.setResolution(CameraResolution.fromValue(request.getResolution()));
            streamConfigChanged = true;
        }
        if (request.getLocation() != null) {
            camera.setLocation(request.getLocation());
        }
        if (request.getRtspUrl() != null) {
            camera.setRtspUrl(request.getRtspUrl());
            streamConfigChanged = true;
            addLog(id, "RTSP URL đã được cập nhật");
        }

        cameraRepository.save(camera);
        log.info("Camera updated: {}", id);

        CameraDTO dto = CameraDTO.fromEntity(camera, streamBaseUrl);
        CameraEventDTO configEvent = CameraEventDTO.configUpdate(id, dto);
        outboxService.saveEvent(TOPIC_CAMERA_EVENTS, id, configEvent);

        if (streamConfigChanged && camera.getStatus() != CameraStatus.OFF) {
            log.info("Stream config changed for camera {}. Restarting FFmpeg process...", id);
            try {
                streamService.restartStream(camera.getCode(), camera.getRtspUrl(), camera.getResolution().getValue(), camera.getFps());
            } catch (Exception e) {
                log.error("Failed to restart stream process for camera {}: {}", id, e.getMessage());
            }
        }

        return dto;
    }

    @Override
    @Transactional
    @CacheEvict(value = {"cameras", "camera-detail"}, allEntries = true)
    public void deleteCamera(String id) {
        Camera camera = findCameraOrThrow(id);
        camera.setActive(false);
        camera.setStatus(CameraStatus.OFF);
        cameraRepository.save(camera);

        // Dừng tiến trình stream khi xóa camera
        try {
            streamService.stopStream(id);
        } catch (Exception e) {
            log.error("Failed to stop stream process for deleted camera {}: {}", id, e.getMessage());
        }

        addLog(id, "Camera đã bị gỡ khỏi hệ thống");
        log.info("Camera soft-deleted: {}", id);

        CameraEventDTO removedEvent = CameraEventDTO.cameraRemoved(id);
        outboxService.saveEvent(TOPIC_CAMERA_EVENTS, id, removedEvent);
    }

    @Override
    @Transactional
    @CacheEvict(value = {"cameras", "camera-detail"}, allEntries = true)
    public CameraDTO reconnectCamera(String id) {
        Camera camera = findCameraOrThrow(id);
        camera.setStatus(CameraStatus.WARN);
        camera.setRecon(1); // Đặt lại bộ đếm kết nối về 1 cho kết nối thủ công
        cameraRepository.save(camera);

        addLog(id, "Kết nối lại thủ công — Lần thử #1");
        CameraEventDTO reconnectEvent = CameraEventDTO.statusChange(id, "warn", "Đang kết nối lại...");
        outboxService.saveEvent(TOPIC_CAMERA_EVENTS, id, reconnectEvent);

        try {
            streamService.restartStream(camera.getCode(), camera.getRtspUrl(), camera.getResolution().getValue(), camera.getFps());
        } catch (Exception e) {
            log.error("Failed to restart stream process for camera {}: {}", id, e.getMessage());
        }

        return CameraDTO.fromEntity(camera, streamBaseUrl);
    }

    @Override
    @Transactional
    @CacheEvict(value = {"cameras", "camera-detail"}, allEntries = true)
    public List<CameraDTO> reconnectAll() {
        List<Camera> errCameras = cameraRepository.findByStatusAndIsActiveTrue(CameraStatus.ERR);
        if (errCameras.isEmpty()) {
            return Collections.emptyList();
        }

        List<CameraLog> logs = new ArrayList<>();

        for (Camera camera : errCameras) {
            camera.setStatus(CameraStatus.WARN);
            camera.setRecon(1);
            try {
                streamService.restartStream(camera.getCode(), camera.getRtspUrl(), camera.getResolution().getValue(), camera.getFps());
            } catch (Exception e) {
                log.error("Failed to restart stream process for camera {}: {}", camera.getCode(), e.getMessage());
            }
            logs.add(CameraLog.builder()
                    .cameraId(camera.getCode())
                    .timestamp(LocalDateTime.now())
                    .message("Khôi phục khẩn cấp — Đang kết nối lại...")
                    .build());
        }

        cameraRepository.saveAll(errCameras);
        cameraLogRepository.saveAll(logs);

        log.info("Reconnect-all triggered for {} cameras", errCameras.size());
        return getAllCamerasNoCache();
    }

    @Override
    public List<CameraLogDTO> getCameraLogs(String id) {
        findCameraOrThrow(id);
        return cameraLogRepository
                .findByCameraIdOrderByTimestampDesc(id, PageRequest.of(0, 50))
                .stream()
                .map(logEntry -> CameraLogDTO.from(logEntry.getCameraId(), logEntry.getTimestamp(), logEntry.getMessage()))
                .toList();
    }

    @Override
    @Transactional
    @CacheEvict(value = {"cameras", "camera-detail"}, allEntries = true)
    public void updateCameraStatus(String id, String newStatus, int latency) {
        Camera camera = cameraRepository.findByCodeAndIsActiveTrue(id).orElse(null);
        if (camera == null || !camera.isActive()) return;

        CameraStatus oldStatus = camera.getStatus();
        CameraStatus parsedStatus = CameraStatus.fromValue(newStatus);
        camera.setStatus(parsedStatus);
        camera.setLat(latency);

        if (CameraStatus.OK == parsedStatus && CameraStatus.OK != oldStatus) {
            camera.setStartedAt(LocalDateTime.now());
            camera.setRecon(0);
            addLog(id, "Kết nối thành công");
        } else if (CameraStatus.ERR == parsedStatus && CameraStatus.ERR != oldStatus) {
            camera.setStartedAt(null);
            addLog(id, "Mất kết nối — Không nhận được frame");
        }

        cameraRepository.save(camera);

        if (oldStatus != parsedStatus) {
            String oldStatusStr = oldStatus != null ? oldStatus.getValue() : "off";
            CameraEventDTO statusEvent = CameraEventDTO.statusChange(id, newStatus, "Trạng thái chuyển từ " + oldStatusStr + " sang " + newStatus);
            outboxService.saveEvent(TOPIC_CAMERA_EVENTS, id, statusEvent);
        }
    }

    @Override
    @Transactional
    public void batchUpdateLatency(Map<String, Integer> latencies) {
        if (latencies == null || latencies.isEmpty()) return;

        List<String> cameraCodes = new ArrayList<>(latencies.keySet());

        // Fetch all cameras in one query
        List<Camera> cameras = cameraRepository.findByCodeInAndIsActiveTrue(cameraCodes);
        if (cameras.isEmpty()) return;

        // Update lat fields and collect cameras exceeding threshold
        List<Camera> highLatencyCameras = new ArrayList<>();
        for (Camera camera : cameras) {
            Integer lat = latencies.get(camera.getCode());
            if (lat != null) {
                camera.setLat(lat);
                if (lat > latencyThresholdMs) {
                    highLatencyCameras.add(camera);
                }
            }
        }

        // Batch persist all latency updates
        cameraRepository.saveAll(cameras);

        // For high-latency cameras: deduplicate warnings
        if (!highLatencyCameras.isEmpty()) {
            List<String> highLatencyCodes = highLatencyCameras.stream()
                    .map(Camera::getCode)
                    .toList();

            List<String> alreadyWarned = warningRepository.findCameraIdsWithActiveUnacknowledgedWarning(
                    highLatencyCodes, WarningType.HIGH_LATENCY);
            Set<String> warnedSet = new HashSet<>(alreadyWarned);

            int created = 0;
            for (Camera camera : highLatencyCameras) {
                if (!warnedSet.contains(camera.getCode())) {
                    warningService.createWarning(
                            camera.getCode(),
                            WarningType.HIGH_LATENCY,
                            WarningSeverity.MEDIUM,
                            String.format("Độ trễ tín hiệu vượt ngưỡng %dms (hiện tại: %dms)",
                                    latencyThresholdMs, camera.getLat())
                    );
                    created++;
                }
            }
            if (created > 0) {
                log.warn("High latency detected for {} camera(s): {}ms threshold exceeded, {} new warning(s) created",
                        highLatencyCameras.size(), latencyThresholdMs, created);
            }
        }
    }

    private Camera findCameraOrThrow(String id) {
        return cameraRepository.findByCodeAndIsActiveTrue(id)
                .orElseThrow(() -> new RuntimeException("Camera not found: " + id));
    }

    private List<CameraDTO> getAllCamerasNoCache() {
        return cameraRepository.findByIsActiveTrue().stream()
                .map(cam -> CameraDTO.fromEntity(cam, streamBaseUrl))
                .toList();
    }

    private void addLog(String cameraId, String message) {
        CameraLog logEntry = CameraLog.builder()
                .cameraId(cameraId)
                .timestamp(LocalDateTime.now())
                .message(message)
                .build();
        cameraLogRepository.save(logEntry);
    }

    private synchronized String generateNextId() {
        if (idCounter.get() == 0) {
            int maxId = cameraRepository.findAll().stream()
                    .map(Camera::getCode)
                    .filter(code -> code != null && code.startsWith("CAM-"))
                    .map(code -> code.replace("CAM-", ""))
                    .mapToInt(s -> {
                        try { return Integer.parseInt(s); }
                        catch (NumberFormatException e) { return 0; }
                    })
                    .max()
                    .orElse(0);
            idCounter.set(maxId);
        }
        int next = idCounter.incrementAndGet();
        return String.format("CAM-%02d", next);
    }

    @Override
    @Transactional
    @CacheEvict(value = {"cameras", "camera-detail"}, allEntries = true)
    public void handleStreamDied(String cameraCode) {
        Camera camera = cameraRepository.findByCodeAndIsActiveTrue(cameraCode).orElse(null);
        if (camera == null || !camera.isActive() || camera.getStatus() == CameraStatus.OFF) {
            return;
        }

        int currentRecon = camera.getRecon();
        if (currentRecon < 5) {
            int nextRecon = currentRecon + 1;
            camera.setRecon(nextRecon);
            camera.setStatus(CameraStatus.WARN);
            cameraRepository.save(camera);

            addLog(cameraCode, "Thử kết nối lại tự động — Lần " + nextRecon);
            CameraEventDTO retryEvent = CameraEventDTO.statusChange(cameraCode, "warn", "Đang thử kết nối lại tự động...");
            outboxService.saveEvent(TOPIC_CAMERA_EVENTS, cameraCode, retryEvent);

            log.info("Stream died for camera {}. Attempting auto-restart {}/5", cameraCode, nextRecon);
            try {
                streamService.startStream(camera.getCode(), camera.getRtspUrl(), camera.getResolution().getValue(), camera.getFps());
            } catch (Exception e) {
                log.error("Failed to auto-restart stream for camera {}: {}", cameraCode, e.getMessage());
            }
        } else {
            camera.setStatus(CameraStatus.ERR);
            camera.setStartedAt(null);
            cameraRepository.save(camera);

            addLog(cameraCode, "Mất kết nối — Không nhận được frame");
            addLog(cameraCode, "Kết nối thất bại liên tiếp. Chuyển sang trạng thái sự cố.");
            CameraEventDTO errEvent = CameraEventDTO.statusChange(cameraCode, "err", "Mất kết nối hoàn toàn sau 5 lần thử");
            outboxService.saveEvent(TOPIC_CAMERA_EVENTS, cameraCode, errEvent);
            // Also publish to alerts topic for critical failures
            outboxService.saveEvent(TOPIC_CAMERA_ALERTS, cameraCode, errEvent);

            log.warn("Stream died for camera {} and reached max retries. Marking as ERR.", cameraCode);
        }
    }

    @Override
    @Transactional
    @CacheEvict(value = {"cameras", "camera-detail"}, allEntries = true)
    public void markOffline(String id, String reason) {
        Camera camera = cameraRepository.findByCodeAndIsActiveTrue(id).orElse(null);
        if (camera == null || !camera.isActive()) {
            return;
        }

        CameraStatus oldStatus = camera.getStatus();
        camera.setStatus(CameraStatus.OFF);
        camera.setStartedAt(null);
        cameraRepository.save(camera);

        addLog(id, "Mất kết nối — " + (reason != null ? reason : "Ngắt kết nối thủ công"));
        CameraEventDTO offlineEvent = CameraEventDTO.statusChange(id, "off", reason != null ? reason : "Camera bị ngắt kết nối");
        outboxService.saveEvent(TOPIC_CAMERA_EVENTS, id, offlineEvent);

        if (oldStatus != CameraStatus.OFF) {
            log.warn("Camera {} marked as OFF. Reason: {}", id, reason);
        }
    }

    @EventListener(ApplicationReadyEvent.class)
    public void initStreams() {
        log.info("VMS Startup: Initializing RTSP stream processes for all active cameras...");
        List<Camera> activeCameras = cameraRepository.findByIsActiveTrue();
        for (Camera camera : activeCameras) {
            if (camera.getStatus() != CameraStatus.OFF) {
                try {
                    streamService.startStream(
                            camera.getCode(),
                            camera.getRtspUrl(),
                            camera.getResolution().getValue(),
                            camera.getFps()
                    );
                    log.info("Successfully launched stream for camera {}", camera.getCode());
                } catch (Exception e) {
                    log.error("Failed to launch stream for camera {} at startup: {}", camera.getCode(), e.getMessage());
                    markOffline(camera.getCode(), "Failed to launch stream");
                }
            }
        }
    }
}
