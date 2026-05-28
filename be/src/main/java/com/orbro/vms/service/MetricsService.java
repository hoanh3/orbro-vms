package com.orbro.vms.service;

import com.orbro.vms.dto.SystemMetricsDTO;

public interface MetricsService {

    SystemMetricsDTO collectMetrics();
}
