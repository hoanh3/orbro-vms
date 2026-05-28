package com.orbro.vms.controller;

import com.orbro.vms.dto.*;
import com.orbro.vms.service.CameraService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/cameras")
@RequiredArgsConstructor
@Slf4j
public class CameraController {

    private final CameraService cameraService;

    @GetMapping
    public ResponseEntity<List<CameraDTO>> getAllCameras() {
        return ResponseEntity.ok(cameraService.getAllCameras());
    }

    @GetMapping("/{id}")
    public ResponseEntity<CameraDTO> getCameraById(@PathVariable String id) {
        return ResponseEntity.ok(cameraService.getCameraById(id));
    }

    @PostMapping
    public ResponseEntity<CameraDTO> createCamera(@Valid @RequestBody CameraRegisterRequest request) {
        CameraDTO created = cameraService.createCamera(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}")
    public ResponseEntity<CameraDTO> updateCamera(
            @PathVariable String id,
            @Valid @RequestBody CameraUpdateRequest request) {
        return ResponseEntity.ok(cameraService.updateCamera(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, String>> deleteCamera(@PathVariable String id) {
        cameraService.deleteCamera(id);
        return ResponseEntity.ok(Map.of("message", "Camera " + id + " đã được xóa thành công"));
    }

    @PostMapping("/{id}/reconnect")
    public ResponseEntity<CameraDTO> reconnectCamera(@PathVariable String id) {
        return ResponseEntity.ok(cameraService.reconnectCamera(id));
    }

    @PostMapping("/reconnect-all")
    public ResponseEntity<List<CameraDTO>> reconnectAll() {
        return ResponseEntity.ok(cameraService.reconnectAll());
    }

    @GetMapping("/{id}/logs")
    public ResponseEntity<List<CameraLogDTO>> getCameraLogs(@PathVariable String id) {
        return ResponseEntity.ok(cameraService.getCameraLogs(id));
    }

    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<Map<String, String>> handleException(RuntimeException e) {
        log.error("API error: {}", e.getMessage());
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(Map.of("error", e.getMessage()));
    }
}
