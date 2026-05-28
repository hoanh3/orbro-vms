package com.orbro.vms.dto;

import lombok.Builder;
import lombok.Getter;

/**
 * Immutable snapshot of FFmpeg stream latency metrics.
 * Written by FfmpegLatencyMonitor daemon thread, read by StreamMonitorScheduler.
 */
@Getter
@Builder
public class LatencySnapshot {
    private final String cameraCode;
    private final double latencyMs;
    private final double fps;
    private final long frameCount;
    private final String status;
}