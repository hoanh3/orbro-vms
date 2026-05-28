package com.orbro.vms.service.impl;

import com.orbro.vms.dto.LatencySnapshot;
import com.orbro.vms.scheduler.FfmpegLatencyMonitor;
import com.orbro.vms.service.StreamService;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import org.springframework.scheduling.annotation.Scheduled;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

@Service
@Slf4j
public class StreamServiceImpl implements StreamService {

    @Value("${vms.stream.ffmpeg-path:ffmpeg}")
    private String ffmpegPath;

    @Value("${vms.stream.gateway-url:rtsp://localhost:8554/}")
    private String gatewayUrl;

    private final Map<String, Process> runningStreams = new ConcurrentHashMap<>();
    private final Map<String, LatencySnapshot> latencyStats = new ConcurrentHashMap<>();
    private final Map<String, FfmpegLatencyMonitor> monitors = new ConcurrentHashMap<>();

    @Override
    public void startStream(String cameraCode, String rtspUrl, String resolution, int fps) {
        Process existingProcess = runningStreams.get(cameraCode);
        Process newProcess = runningStreams.compute(cameraCode, (code, existing) -> {
            if (existing != null && existing.isAlive()) {
                existing.destroyForcibly();
                log.info("FFmpeg stream stopped for camera {} (restarting)", code);
            }
            try {
                return startFfmpegProcess(code, rtspUrl, resolution, fps);
            } catch (IOException e) {
                log.error("Failed to start FFmpeg stream for camera {}: {}", code, e.getMessage());
                return null;
            }
        });

        if (newProcess == null) {
            throw new RuntimeException("Cannot start FFmpeg process for " + cameraCode);
        }

        FfmpegLatencyMonitor monitor = monitors.compute(cameraCode, (code, oldMonitor) -> {
            if (oldMonitor != null) {
                oldMonitor.stop();
            }
            FfmpegLatencyMonitor newMonitor = new FfmpegLatencyMonitor(code, latencyStats);
            newMonitor.startMonitoring(newProcess);
            return newMonitor;
        });

        log.info("FFmpeg stream started for camera {}: {} (fps={})", cameraCode, rtspUrl, fps);
    }

    private Process startFfmpegProcess(String cameraCode, String rtspUrl, String resolution, int fps) throws IOException {
        String pathSegment = cameraCode.toLowerCase().replace("-", "");
        String rtspTarget = gatewayUrl + "/" + pathSegment;

        String scaleFilter = "1280:720";
        if (resolution != null) {
            scaleFilter = resolution.toLowerCase().replace("x", ":").replace("×", ":");
        }
        String vfArg = String.format("scale=%s,fps=%d", scaleFilter, fps);

        ProcessBuilder pb = new ProcessBuilder(
            ffmpegPath,
            "-rtsp_transport", "tcp",
            "-i", rtspUrl,
            "-vf", vfArg,
            "-c:v", "libx264",
            "-preset", "veryfast",
            "-tune", "zerolatency",
            "-progress", "pipe:2",
            "-f", "rtsp",
            rtspTarget
        );
        pb.redirectOutput(ProcessBuilder.Redirect.DISCARD);
        pb.redirectError(ProcessBuilder.Redirect.PIPE);

        return pb.start();
    }

    @Override
    public void stopStream(String cameraCode) {
        FfmpegLatencyMonitor monitor = monitors.remove(cameraCode);
        if (monitor != null) {
            monitor.stop();
        }

        Process process = runningStreams.remove(cameraCode);
        latencyStats.remove(cameraCode);

        if (process != null && process.isAlive()) {
            process.destroyForcibly();
            // Nếu muốn check, dùng waitFor hoặc isAlive sau đó:
            try {
                boolean exited = process.waitFor(3, TimeUnit.SECONDS);
                if (!exited) {
                    log.warn("FFmpeg for {} did not terminate after force kill", cameraCode);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            log.info("FFmpeg stream stopped for camera {}", cameraCode);
        }
    }

    @Override
    public void restartStream(String cameraCode, String rtspUrl, String resolution, int fps) {
        log.info("Restarting stream for camera {} (fps={})", cameraCode, fps);
        startStream(cameraCode, rtspUrl, resolution, fps);
    }

    @Override
    public boolean isStreamAlive(String cameraCode) {
        Process process = runningStreams.get(cameraCode);
        return process != null && process.isAlive();
    }

    @Override
    public Map<String, Process> getRunningStreams() {
        return Map.copyOf(runningStreams);
    }

    @Override
    public Map<String, LatencySnapshot> getLatencyStats() {
        return Map.copyOf(latencyStats);
    }

    @Scheduled(fixedRate = 6000)
    public void logRunningStreamsCount() {
        log.debug("Running streams count: {}", runningStreams.size());
    }

    @Override
    @PreDestroy
    public void shutdownAll() {
        log.info("Shutting down all {} FFmpeg streams...", runningStreams.size());

        monitors.forEach((id, monitor) -> {
            monitor.stop();
        });
        monitors.clear();

        runningStreams.forEach((id, process) -> {
            if (process.isAlive()) {
                process.destroyForcibly();
            }
        });
        runningStreams.clear();
        latencyStats.clear();
    }
}