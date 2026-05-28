package com.orbro.vms.config;

import com.orbro.vms.websocket.MonitoringWebSocketHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

/**
 * Cấu hình WebSocket endpoint /ws/monitoring.
 * Cho phép CORS từ frontend React dev server (port 5173).
 */
@Configuration
@EnableWebSocket
@RequiredArgsConstructor
public class WebSocketConfig implements WebSocketConfigurer {

    private final MonitoringWebSocketHandler monitoringHandler;

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(monitoringHandler, "/ws/monitoring")
                .setAllowedOrigins("http://localhost:5173", "http://localhost:3000", "*");
    }
}
