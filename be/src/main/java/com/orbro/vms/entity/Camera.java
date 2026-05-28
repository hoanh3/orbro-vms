package com.orbro.vms.entity;

import com.orbro.vms.constants.CameraStatus;
import com.orbro.vms.constants.CameraResolution;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

/**
 * Entity đại diện cho một camera trong hệ thống VMS.
 * Lưu trữ cấu hình, trạng thái kết nối, và thông tin luồng RTSP.
 */
@Entity
@Table(name = "cameras")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Camera {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false, length = 50, unique = true)
    private String code;

    @Column(nullable = false, length = 100)
    private String name;

    /**
     * Trạng thái hiện tại của luồng stream.
     * Giá trị: ok | warn | err | off
     */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private CameraStatus status = CameraStatus.OFF;

    @Builder.Default
    private int fps = 15;

    /** Độ trễ tín hiệu hiện tại (ms) */
    @Builder.Default
    private int lat = 0;

    /** Số lần tự động kết nối lại */
    @Builder.Default
    private int recon = 0;

    /** Số lần thử reconnect khi OFF — dùng cho backoff logic */
    @Column(name = "offline_reconnect_attempts")
    @Builder.Default
    private int offlineReconnectAttempts = 0;

    /** Thời điểm thử reconnect OFF cuối cùng — dùng cho backoff logic */
    @Column(name = "last_offline_reconnect")
    private LocalDateTime lastOfflineReconnect;

    /** Thời điểm bắt đầu kết nối thành công (dùng để tính uptime) */
    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    @Builder.Default
    private CameraResolution resolution = CameraResolution.RES_1080P;

    /** Vị trí lắp đặt vật lý */
    @Column(length = 150)
    private String location;

    /** URL luồng RTSP nguồn từ camera vật lý */
    @Column(name = "rtsp_url", nullable = false, length = 255)
    private String rtspUrl;

    @Column(name = "is_active")
    @Builder.Default
    private boolean isActive = true;

    @Column(name = "created_at", updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at")
    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();

    @PreUpdate
    public void preUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

