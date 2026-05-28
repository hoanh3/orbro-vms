package com.orbro.vms.dto;

import jakarta.validation.constraints.*;
import lombok.*;

/**
 * Request body để cập nhật cấu hình camera qua PUT /api/cameras/{id}.
 * Tất cả trường đều optional — chỉ cập nhật những trường được truyền.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CameraUpdateRequest {

    @Size(max = 100)
    private String name;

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
