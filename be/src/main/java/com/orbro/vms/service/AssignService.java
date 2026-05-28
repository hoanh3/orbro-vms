package com.orbro.vms.service;

import java.util.Map;

/**
 * Service phân phối SFU node cho client WebRTC.
 * Khi client muốn xem stream camera, service sẽ chọn ngẫu nhiên
 * một SFU node từ danh sách cấu hình và trả về URL kết nối.
 */
public interface AssignService {

    /** Chọn ngẫu nhiên một SFU node và trả về URL WebRTC cho camera */
    Map<String, String> assignSfuNode(String cameraCode);
}
