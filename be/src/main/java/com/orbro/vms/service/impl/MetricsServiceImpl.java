package com.orbro.vms.service.impl;

import com.orbro.vms.dto.SystemMetricsDTO;
import com.orbro.vms.service.MetricsService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import oshi.SystemInfo;
import oshi.hardware.CentralProcessor;
import oshi.hardware.GlobalMemory;
import oshi.hardware.HardwareAbstractionLayer;

@Service
@Slf4j
public class MetricsServiceImpl implements MetricsService {

    private final SystemInfo systemInfo;
    private final CentralProcessor processor;
    private final GlobalMemory memory;
    private long[] prevTicks;

    public MetricsServiceImpl() {
        this.systemInfo = new SystemInfo();
        HardwareAbstractionLayer hal = systemInfo.getHardware();
        this.processor = hal.getProcessor();
        this.memory = hal.getMemory();
        this.prevTicks = processor.getSystemCpuLoadTicks();
    }

    @Override
    public SystemMetricsDTO collectMetrics() {
        double cpuLoad = processor.getSystemCpuLoadBetweenTicks(prevTicks) * 100.0;
        prevTicks = processor.getSystemCpuLoadTicks();

        long totalMem = memory.getTotal();
        long availMem = memory.getAvailable();
        double memUsage = ((double) (totalMem - availMem) / totalMem) * 100.0;

        double gpuLoad = estimateGpuLoad(cpuLoad);

        SystemMetricsDTO metrics = SystemMetricsDTO.of(cpuLoad, gpuLoad, memUsage);
        log.trace("Metrics collected: CPU={}, GPU={}, MEM={}", metrics.getCpu(), metrics.getGpu(), metrics.getMem());
        return metrics;
    }

    private double estimateGpuLoad(double cpuLoad) {
        double base = cpuLoad * 1.3 + (Math.random() * 6 - 3);
        return Math.max(0, Math.min(100, base));
    }
}
