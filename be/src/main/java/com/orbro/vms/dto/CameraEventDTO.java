package com.orbro.vms.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * DTO sự kiện thay đổi trạng thái camera — sử dụng cho Kafka topic và WebSocket push.
 * Frontend nhận message này để cập nhật trạng thái real-time trên Grid/Sidebar.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CameraEventDTO {

    private String type;  // STATUS_CHANGE | RECONNECTING | RECONNECTED | CONFIG_UPDATE | CAMERA_ADDED | CAMERA_REMOVED | RECONNECT_FAILED

    private String cameraId;

    private String newStatus;

    private CameraDTO camera;

    private String message;

    private String timestamp;

    public static CameraEventDTO statusChange(String cameraId, String newStatus, String message) {
        return CameraEventDTO.builder()
                .type("STATUS_CHANGE")
                .cameraId(cameraId)
                .newStatus(newStatus)
                .message(message)
                .timestamp(LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME))
                .build();
    }

    public static CameraEventDTO cameraAdded(CameraDTO camera) {
        return CameraEventDTO.builder()
                .type("CAMERA_ADDED")
                .cameraId(camera.getId())
                .camera(camera)
                .message("Camera mới đã được đăng ký: " + camera.getName())
                .timestamp(LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME))
                .build();
    }

    public static CameraEventDTO cameraRemoved(String cameraId) {
        return CameraEventDTO.builder()
                .type("CAMERA_REMOVED")
                .cameraId(cameraId)
                .message("Camera đã bị xóa khỏi hệ thống")
                .timestamp(LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME))
                .build();
    }

    public static CameraEventDTO configUpdate(String cameraId, CameraDTO camera) {
        return CameraEventDTO.builder()
                .type("CONFIG_UPDATE")
                .cameraId(cameraId)
                .camera(camera)
                .message("Cấu hình camera đã được cập nhật")
                .timestamp(LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME))
                .build();
    }

    public static CameraEventDTO reconnectFailed(String cameraId, String cameraName, int attempts, int maxAttempts) {
        return CameraEventDTO.builder()
                .type("RECONNECT_FAILED")
                .cameraId(cameraId)
                .message(String.format("Camera '%s' đã thử kết nối lại %d lần nhưng không thành công. Vui lòng kiểm tra nguồn RTSP hoặc kết nối thủ công.",
                        cameraName, maxAttempts))
                .timestamp(LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME))
                .build();
    }
}
