package com.orbro.vms.dto;

import jakarta.validation.constraints.*;
import lombok.*;

/**
 * Request body để đăng ký camera mới qua POST /api/cameras.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CameraRegisterRequest {

    @NotBlank(message = "Tên camera không được để trống")
    @Size(max = 100)
    private String name;

    @NotBlank(message = "RTSP URL không được để trống")
    @Size(max = 255)
    private String rtspUrl;

    @Size(max = 150)
    private String location;

    @Size(max = 20)
    private String resolution;

    @Min(1)
    @Max(30)
    private Integer fps;
}
