package com.orbro.vms.service;

import com.orbro.vms.dto.CameraEventDTO;

public interface KafkaEventService {

    void sendCameraEvent(CameraEventDTO event);

    void sendCameraAlert(CameraEventDTO event);
}
