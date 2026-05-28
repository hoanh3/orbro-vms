package com.orbro.vms.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * DTO nhật ký hoạt động camera — hiển thị trong Detail Drawer.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CameraLogDTO {

    private String cameraId;
    private String timestamp;
    private String formattedTime;
    private String message;

    private static final DateTimeFormatter ISO_FMT = DateTimeFormatter.ISO_LOCAL_DATE_TIME;
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

    public static CameraLogDTO from(String cameraId, LocalDateTime ts, String message) {
        return CameraLogDTO.builder()
                .cameraId(cameraId)
                .timestamp(ts.format(ISO_FMT))
                .formattedTime(ts.format(TIME_FMT))
                .message(message)
                .build();
    }
}
