package com.orbro.vms.controller;

import com.orbro.vms.service.AssignService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Controller phân phối SFU node cho WebRTC playback.
 * Client gọi GET /play/{cameraCode} để nhận URL kết nối vào SFU node
 * phục vụ luồng stream của camera tương ứng.
 */
@RestController
@RequiredArgsConstructor
@Slf4j
public class AssignController {

    private final AssignService assignService;

    @GetMapping("/play/{cameraCode}")
    public ResponseEntity<Map<String, String>> playCamera(@PathVariable String cameraCode) {
        return ResponseEntity.ok(assignService.assignSfuNode(cameraCode));
    }

    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<Map<String, String>> handleException(RuntimeException e) {
        log.error("Assign error: {}", e.getMessage());
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(Map.of("error", e.getMessage()));
    }
}
