package com.orbro.vms.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * DTO tài nguyên phần cứng hệ thống — đẩy qua WebSocket mỗi 4 giây.
 * Hiển thị trên Topbar (CPU, Memory, GPU).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SystemMetricsDTO {

    private double cpu;

    private double gpu;

    private double mem;

    private String timestamp;

    public static SystemMetricsDTO of(double cpu, double gpu, double mem) {
        return SystemMetricsDTO.builder()
                .cpu(Math.round(cpu * 10.0) / 10.0)
                .gpu(Math.round(gpu * 10.0) / 10.0)
                .mem(Math.round(mem * 10.0) / 10.0)
                .timestamp(LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME))
                .build();
    }
}
