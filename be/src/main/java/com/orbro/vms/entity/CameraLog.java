package com.orbro.vms.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "camera_logs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CameraLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "camera_id", nullable = false, length = 50)
    private String cameraId;

    @Builder.Default
    private LocalDateTime timestamp = LocalDateTime.now();

    @Column(nullable = false, length = 255)
    private String message;
}
