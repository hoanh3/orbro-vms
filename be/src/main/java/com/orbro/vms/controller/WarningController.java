package com.orbro.vms.controller;

import com.orbro.vms.dto.WarningDTO;
import com.orbro.vms.dto.WarningCreateRequest;
import com.orbro.vms.constants.WarningSeverity;
import com.orbro.vms.constants.WarningType;
import com.orbro.vms.service.WarningService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * REST Controller quản lý cảnh báo.
 */
@RestController
@RequestMapping("/api/warnings")
@RequiredArgsConstructor
@Slf4j
public class WarningController {

    private final WarningService warningService;

    @GetMapping
    public ResponseEntity<List<WarningDTO>> getAllWarnings() {
        return ResponseEntity.ok(warningService.getAllWarnings());
    }

    @GetMapping("/{id}")
    public ResponseEntity<WarningDTO> getWarningById(@PathVariable Integer id) {
        return ResponseEntity.ok(warningService.getWarningById(id));
    }

    @GetMapping("/camera/{cameraId}")
    public ResponseEntity<List<WarningDTO>> getWarningsByCamera(@PathVariable String cameraId) {
        return ResponseEntity.ok(warningService.getWarningsByCamera(cameraId));
    }

    @GetMapping("/unacknowledged")
    public ResponseEntity<List<WarningDTO>> getUnacknowledgedWarnings() {
        return ResponseEntity.ok(warningService.getUnacknowledgedWarnings());
    }

    @GetMapping("/count/unacknowledged")
    public ResponseEntity<Map<String, Long>> getUnacknowledgedCount() {
        return ResponseEntity.ok(Map.of("count", warningService.getUnacknowledgedCount()));
    }

    @PostMapping
    public ResponseEntity<WarningDTO> createWarning(@RequestBody WarningCreateRequest request) {
        WarningDTO created = warningService.createWarning(
                request.getCameraId(),
                WarningType.fromValue(request.getWarningType()),
                WarningSeverity.fromValue(request.getSeverity()),
                request.getMessage()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}/acknowledge")
    public ResponseEntity<WarningDTO> acknowledgeWarning(@PathVariable Integer id) {
        return ResponseEntity.ok(warningService.acknowledgeWarning(id));
    }

    @PutMapping("/acknowledge-all")
    public ResponseEntity<Map<String, String>> acknowledgeAllWarnings() {
        warningService.acknowledgeAllWarnings();
        return ResponseEntity.ok(Map.of("message", "Tất cả cảnh báo đã được xác nhận"));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, String>> deleteWarning(@PathVariable Integer id) {
        warningService.deleteWarning(id);
        return ResponseEntity.ok(Map.of("message", "Cảnh báo " + id + " đã được xóa thành công"));
    }

    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<Map<String, String>> handleException(RuntimeException e) {
        log.error("API error: {}", e.getMessage());
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(Map.of("error", e.getMessage()));
    }
}