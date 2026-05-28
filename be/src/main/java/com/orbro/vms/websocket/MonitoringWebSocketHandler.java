package com.orbro.vms.websocket;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.orbro.vms.dto.CameraEventDTO;
import com.orbro.vms.dto.CameraLatencyDTO;
import com.orbro.vms.dto.SystemMetricsDTO;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

@Component
@RequiredArgsConstructor
@Slf4j
public class MonitoringWebSocketHandler extends TextWebSocketHandler {

    private static final long PING_INTERVAL_SEC = 30;
    private static final long PONG_TIMEOUT_SEC = 10;

    private final ObjectMapper objectMapper;

    private final Set<WebSocketSession> sessions = ConcurrentHashMap.newKeySet();

    // Track pending ping count per session.
    // Incremented before sending ping, decremented on pong receive.
    // If value didn't change within PONG_TIMEOUT_SEC, session is dead.
    private final Map<WebSocketSession, AtomicInteger> pendingPings = new ConcurrentHashMap<>();

    private ScheduledExecutorService pingScheduler;

    @PostConstruct
    public void init() {
        pingScheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "ws-ping-scheduler");
            t.setDaemon(true);
            return t;
        });
        pingScheduler.scheduleAtFixedRate(this::sendPingsAndCheckDeadSessions, PING_INTERVAL_SEC, PING_INTERVAL_SEC, TimeUnit.SECONDS);
        log.info("WebSocket ping scheduler started (interval={}s, pong-timeout={}s)", PING_INTERVAL_SEC, PONG_TIMEOUT_SEC);
    }

    @PreDestroy
    public void shutdown() {
        if (pingScheduler != null) {
            pingScheduler.shutdownNow();
        }
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        sessions.add(session);
        pendingPings.remove(session); // clean any stale entry
        log.info("WebSocket client connected: {} (total: {})", session.getId(), sessions.size());
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        sessions.remove(session);
        pendingPings.remove(session);
        log.info("WebSocket client disconnected: {} (total: {})", session.getId(), sessions.size());
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        try {
            JsonNode node = objectMapper.readTree(message.getPayload());
            String type = node.has("type") ? node.get("type").asText() : null;

            if ("pong".equals(type)) {
                // Client responded to ping — clear pending counter
                pendingPings.remove(session);
            } else {
                log.debug("Received message from client {}: {}", session.getId(), message.getPayload());
            }
        } catch (Exception e) {
            log.debug("Received message from client {}: {}", session.getId(), message.getPayload());
        }
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        log.error("WebSocket transport error for session {}: {}", session.getId(), exception.getMessage());
        sessions.remove(session);
        pendingPings.remove(session);
    }

    // ─── PING / PONG ───────────────────────────────────────────────

    private void sendPingsAndCheckDeadSessions() {
        if (sessions.isEmpty()) return;

        for (WebSocketSession session : sessions) {
            if (!session.isOpen()) {
                sessions.remove(session);
                pendingPings.remove(session);
                continue;
            }

            // Send ping and track pending count
            AtomicInteger pending = pendingPings.computeIfAbsent(session, k -> new AtomicInteger(0));
            int beforePing = pending.incrementAndGet();

            try {
                synchronized (session) {
                    session.sendMessage(new TextMessage("{\"type\":\"ping\"}"));
                }
                log.trace("Ping sent to session {}", session.getId());
            } catch (IOException e) {
                log.warn("Failed to send ping to session {}: {}", session.getId(), e.getMessage());
                sessions.remove(session);
                pendingPings.remove(session);
                continue;
            }

            // Schedule pong-timeout check: if pending count hasn't changed, session is dead
            schedulePongTimeout(session, pending, beforePing);
        }
    }

    private void schedulePongTimeout(WebSocketSession session, AtomicInteger pending, int expectedCount) {
        pingScheduler.schedule(() -> {
            if (!session.isOpen()) return;

            AtomicInteger current = pendingPings.get(session);
            if (current != null && current.get() == expectedCount) {
                // No pong received within timeout — session is dead
                log.warn("WebSocket session {} did not respond to ping within {}s, removing",
                        session.getId(), PONG_TIMEOUT_SEC);
                sessions.remove(session);
                pendingPings.remove(session);
            }
        }, PONG_TIMEOUT_SEC, TimeUnit.SECONDS);
    }

    // ─── BROADCAST METHODS ─────────────────────────────────────────

    public void broadcastMetrics(SystemMetricsDTO metrics) {
        broadcast("metrics", metrics);
    }

    public void broadcastCameraEvent(CameraEventDTO event) {
        broadcast("camera-event", event);
    }

    public void broadcastLatency(CameraLatencyDTO latency) {
        broadcast("camera-latency", latency);
    }

    private void broadcast(String type, Object data) {
        if (sessions.isEmpty()) return;

        try {
            String json = objectMapper.writeValueAsString(Map.of(
                    "type", type,
                    "data", data
            ));
            TextMessage textMessage = new TextMessage(json);

            for (WebSocketSession session : sessions) {
                if (!session.isOpen()) {
                    sessions.remove(session);
                    continue;
                }
                try {
                    synchronized (session) {
                        session.sendMessage(textMessage);
                    }
                } catch (IOException e) {
                    log.warn("Failed to send to session {}: {}", session.getId(), e.getMessage());
                    sessions.remove(session);
                }
            }
        } catch (Exception e) {
            log.error("Broadcast error: {}", e.getMessage());
        }
    }

    public int getActiveSessionCount() {
        return sessions.size();
    }
}