package com.orbro.vms.dto;

import com.orbro.vms.entity.Warning;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WarningDTO {

    private Integer id;

    private String cameraId;

    private String warningType;

    private String severity;

    private String message;

    private boolean acknowledged;

    private LocalDateTime createdAt;

    public static WarningDTO fromEntity(Warning warning) {
        return WarningDTO.builder()
                .id(warning.getId())
                .cameraId(warning.getCameraId())
                .warningType(warning.getWarningType() != null ? warning.getWarningType().getValue() : null)
                .severity(warning.getSeverity() != null ? warning.getSeverity().getValue() : null)
                .message(warning.getMessage())
                .acknowledged(warning.isAcknowledged())
                .createdAt(warning.getCreatedAt())
                .build();
    }
}