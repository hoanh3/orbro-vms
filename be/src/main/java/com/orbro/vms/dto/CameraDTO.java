package com.orbro.vms.dto;

import com.orbro.vms.entity.Camera;
import com.orbro.vms.constants.CameraStatus;
import lombok.*;

import java.time.Duration;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CameraDTO {

    private String id;

    private String name;

    private String status;

    private int fps;

    private int lat;

    private int recon;

    private String uptime;

    private String res;

    private String loc;

    private String streamUrl;

    private String rtspUrl;

    public static CameraDTO fromEntity(Camera camera, String streamBaseUrl) {
        String uptime = "—";
        if (camera.getStartedAt() != null && camera.getStatus() != CameraStatus.ERR && camera.getStatus() != CameraStatus.OFF) {
            Duration duration = Duration.between(camera.getStartedAt(), LocalDateTime.now());
            long hours = duration.toHours();
            long minutes = duration.toMinutesPart();
            uptime = String.format("%02dh %02dm", hours, minutes);
        }

        return CameraDTO.builder()
                .id(camera.getCode())
                .name(camera.getName())
                .status(camera.getStatus() != null ? camera.getStatus().getValue() : null)
                .fps(camera.getFps())
                .lat(camera.getLat())
                .recon(camera.getRecon())
                .uptime(uptime)
                .res(camera.getResolution() != null ? camera.getResolution().getValue() : null)
                .loc(camera.getLocation())
                .rtspUrl(camera.getRtspUrl())
                .build();
    }
}
