package com.orbro.vms.service.impl;

import com.orbro.vms.repository.CameraRepository;
import com.orbro.vms.service.AssignService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Triển khai dịch vụ phân phối SFU node.
 * Chọn ngẫu nhiên một node từ danh sách cấu hình {@code vms.sfu.nodes}
 * và ghép với đường dẫn camera để tạo URL WebRTC hoàn chỉnh.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AssignServiceImpl implements AssignService {

    private final CameraRepository cameraRepository;

    @Value("${vms.sfu.nodes:http://192.168.89.130:8889}")
    private List<String> sfuNodes;

    @Override
    public Map<String, String> assignSfuNode(String cameraCode) {
        // Kiểm tra camera tồn tại và đang hoạt động
        cameraRepository.findByCodeAndIsActiveTrue(cameraCode)
                .orElseThrow(() -> new RuntimeException("Camera not found: " + cameraCode));

        if (sfuNodes == null || sfuNodes.isEmpty()) {
            throw new RuntimeException("No SFU nodes configured in system");
        }

        // Chọn ngẫu nhiên một SFU node
        String selectedNode = sfuNodes.get(ThreadLocalRandom.current().nextInt(sfuNodes.size()));

        // Xây dựng đường dẫn stream (CAM-01 -> cam01)
        String pathSegment = cameraCode.toLowerCase().replace("-", "");

        // Loại bỏ dấu / cuối nếu có
        String baseUrl = selectedNode.endsWith("/")
                ? selectedNode.substring(0, selectedNode.length() - 1)
                : selectedNode;

        String webrtcUrl = baseUrl + "/" + pathSegment;

        log.info("Assigned camera {} to SFU node: {}", cameraCode, webrtcUrl);

        return Map.of(
                "cameraCode", cameraCode,
                "url", webrtcUrl
        );
    }
}
