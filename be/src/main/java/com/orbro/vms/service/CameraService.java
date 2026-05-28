package com.orbro.vms.service;

import com.orbro.vms.dto.*;
import java.util.List;

public interface CameraService {

    List<CameraDTO> getAllCameras();

    CameraDTO getCameraById(String id);

    CameraDTO createCamera(CameraRegisterRequest request);

    CameraDTO updateCamera(String id, CameraUpdateRequest request);

    void deleteCamera(String id);

    CameraDTO reconnectCamera(String id);

    List<CameraDTO> reconnectAll();

    List<CameraLogDTO> getCameraLogs(String id);

    void updateCameraStatus(String id, String newStatus, int latency);

    /**
     * Batch update camera latencies and create HIGH_LATENCY warnings
     * with deduplication. Only creates a warning if the camera does not
     * already have an active, unacknowledged HIGH_LATENCY warning.
     *
     * @param latencies map of cameraCode -> latency in ms
     */
    void batchUpdateLatency(java.util.Map<String, Integer> latencies);

    void handleStreamDied(String cameraCode);

    void markOffline(String id, String reason);
}
