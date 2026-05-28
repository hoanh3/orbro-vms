package com.orbro.vms.service;

import com.orbro.vms.dto.LatencySnapshot;

import java.util.Map;

public interface StreamService {

    void startStream(String cameraCode, String rtspUrl, String resolution, int fps);

    void stopStream(String cameraCode);

    void restartStream(String cameraCode, String rtspUrl, String resolution, int fps);

    boolean isStreamAlive(String cameraCode);

    Map<String, Process> getRunningStreams();

    Map<String, LatencySnapshot> getLatencyStats();

    void shutdownAll();
}
