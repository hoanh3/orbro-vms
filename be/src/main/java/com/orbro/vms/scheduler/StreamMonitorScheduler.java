package com.orbro.vms.scheduler;

import com.orbro.vms.dto.CameraLatencyDTO;
import com.orbro.vms.dto.LatencySnapshot;
import com.orbro.vms.service.CameraService;
import com.orbro.vms.service.StreamService;
import com.orbro.vms.websocket.MonitoringWebSocketHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Scheduler giám sát trạng thái luồng stream.
 * Định kỳ kiểm tra xem tiến trình FFmpeg của mỗi camera có còn hoạt động không.
 * Nếu phát hiện tiến trình đã chết, cập nhật trạng thái camera sang 'err'
 * và kích hoạt tự động kết nối lại.
 * Đồng thời đọc latency stats từ FfmpegLatencyMonitor và cập nhật camera.lat.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class StreamMonitorScheduler {

    private final StreamService streamService;
    private final CameraService cameraService;
    private final MonitoringWebSocketHandler webSocketHandler;

    @Scheduled(fixedRateString = "${vms.stream.health-check-interval:10}000")
    public void checkStreamHealth() {
        Map<String, Process> streams = streamService.getRunningStreams();

        if (streams.isEmpty()) {
            return;
        }

        for (Map.Entry<String, Process> entry : streams.entrySet()) {
            String cameraCode = entry.getKey();
            Process process = entry.getValue();

            if (!process.isAlive()) {
                log.warn("FFmpeg process died for camera {}. Triggering handleStreamDied.", cameraCode);
                cameraService.handleStreamDied(cameraCode);
            }
        }
    }

    @Scheduled(fixedRateString = "${vms.stream.health-check-interval:10}000")
    public void updateLatencyMetrics() {
        Map<String, LatencySnapshot> stats = streamService.getLatencyStats();
        if (stats.isEmpty()) {
            return;
        }

        Map<String, Integer> latencies = new java.util.HashMap<>();
        for (Map.Entry<String, LatencySnapshot> entry : stats.entrySet()) {
            LatencySnapshot snapshot = entry.getValue();
            int latency = (int) snapshot.getLatencyMs();
            if (latency > 0) {
                latencies.put(entry.getKey(), latency);
                log.trace("Latency for {}: {}ms (fps={}, status={})",
                        entry.getKey(), latency, snapshot.getFps(), snapshot.getStatus());
            }
        }

        if (!latencies.isEmpty()) {
            cameraService.batchUpdateLatency(latencies);

            // Push latency updates directly to WebSocket clients (bypass Kafka)
            for (Map.Entry<String, LatencySnapshot> entry : stats.entrySet()) {
                LatencySnapshot snapshot = entry.getValue();
                if (snapshot.getLatencyMs() > 0) {
                    CameraLatencyDTO dto = CameraLatencyDTO.fromSnapshot(
                            entry.getKey(),
                            snapshot.getLatencyMs(),
                            snapshot.getFps(),
                            snapshot.getFrameCount(),
                            snapshot.getStatus()
                    );
                    webSocketHandler.broadcastLatency(dto);
                }
            }
        }
    }
}