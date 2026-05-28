package com.orbro.vms.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

/**
 * Request DTO để tạo cảnh báo mới.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WarningCreateRequest {

    @Size(max = 50)
    private String cameraId;

    @NotBlank(message = "Loại cảnh báo không được để trống")
    @Size(max = 30)
    private String warningType;

    @Size(max = 20)
    private String severity;

    @NotBlank(message = "Nội dung cảnh báo không được để trống")
    @Size(max = 500)
    private String message;
}