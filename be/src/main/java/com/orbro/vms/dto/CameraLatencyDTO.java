package com.orbro.vms.dto;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Getter
@Builder
public class CameraLatencyDTO {
    private final String cameraId;
    private final int lat;
    private final double fps;
    private final long frameCount;
    private final String status;
    private final String timestamp;

    public static CameraLatencyDTO fromSnapshot(String cameraId, double latencyMs, double fps,
                                                  long frameCount, String status) {
        return CameraLatencyDTO.builder()
                .cameraId(cameraId)
                .lat((int) latencyMs)
                .fps(fps)
                .frameCount(frameCount)
                .status(status)
                .timestamp(LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME))
                .build();
    }
}