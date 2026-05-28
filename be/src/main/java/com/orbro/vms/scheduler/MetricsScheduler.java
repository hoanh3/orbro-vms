package com.orbro.vms.scheduler;

import com.orbro.vms.dto.SystemMetricsDTO;
import com.orbro.vms.service.MetricsService;
import com.orbro.vms.websocket.MonitoringWebSocketHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class MetricsScheduler {

    private final MetricsService metricsService;
    private final MonitoringWebSocketHandler webSocketHandler;

    @Scheduled(fixedRateString = "${vms.metrics.push-interval:4}000")
    public void pushMetrics() {
        if (webSocketHandler.getActiveSessionCount() == 0) {
            return;
        }

        SystemMetricsDTO metrics = metricsService.collectMetrics();
        webSocketHandler.broadcastMetrics(metrics);

        log.trace("Metrics pushed to {} clients: CPU={}, MEM={}, GPU={}",
                webSocketHandler.getActiveSessionCount(),
                metrics.getCpu(), metrics.getMem(), metrics.getGpu());
    }
}
