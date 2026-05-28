# AI Usage Log

## AI Tool Information

| Field | Value |
|---|---|
| **Tool** | Antigravity |
| **Model** | Gemini Flash |
| **Provider** | Google |
| **Role in project** | Design partner, code generator, documentation assistant, debugger |

---

## Summary of AI Usage

AI was used as a collaborative design partner throughout the VMS PRO project. The primary use cases were: (1) analyzing system architecture and proposing implementation approaches, (2) generating boilerplate code for new features, (3) refactoring existing code for correctness, (4) setting up Docker infrastructure, and (5) producing technical documentation. All AI-generated code was verified against existing codebase patterns and manually modified before commit.

---

## Major Conversation Segments

### Conversation 1: Latency Real-Time Push (WebSocket, Bypass Kafka)

**Topic:** How does the current latency update flow work from FFmpeg monitor → DB → frontend?

**AI Analysis:** The AI analyzed the codebase and identified that `StreamMonitorScheduler.updateLatencyMetrics()` saves latency to DB via `cameraService.batchUpdateLatency()` but does NOT push the data to WebSocket clients. The current flow relies on clients polling `/api/cameras` to see updated latency — there is no real-time push mechanism.

**AI Proposal (Approach 3):** Bypass Kafka entirely for latency updates. Create a `CameraLatencyDTO`, add a `broadcastLatency()` method to `MonitoringWebSocketHandler`, and call it from `StreamMonitorScheduler` after DB save. This is appropriate because latency is high-frequency (10s) and does not need Kafka's durability guarantees.

**User Decision:** User chose Approach 3 and asked for implementation on both BE and FE.

**AI Implementation:**
- Created `CameraLatencyDTO.java` with factory method `fromSnapshot()`
- Added `broadcastLatency()` to `MonitoringWebSocketHandler`
- Updated `StreamMonitorScheduler.updateLatencyMetrics()` to call `webSocketHandler.broadcastLatency(dto)` after DB save

**What I Modified:**
- Added `@RequiredArgsConstructor` injection for `MonitoringWebSocketHandler` in `StreamMonitorScheduler` (AI missed the constructor injection pattern consistent with other services in the codebase)
- Verified the DTO field names (`cameraId`, `lat`, `fps`, `frameCount`, `status`, `timestamp`) match what the frontend handler expects

**Verification:**
- Reviewed `App.jsx` WebSocket handler to confirm `message.data.cameraId` and `message.data.lat` map correctly
- Confirmed `camera.lat` is displayed in `VideoGrid.jsx` cell footer
- Reviewed the atomic `ConcurrentHashMap.compute()` in `StreamServiceImpl` that prevents race conditions on stream restart

---

### Conversation 2: RECONNECT_FAILED Warning for Offline Cameras

**Topic:** Implement proactive warning when `OfflineCameraReconnectScheduler` detects that an offline camera is approaching permanent failure.

**AI Analysis:** When `attempts >= maxAttempts` (10), the scheduler skips reconnection silently. The AI identified this as a gap — operators should be alerted before the camera reaches permanent failure (e.g., at attempt 7 of 10).

**AI Proposal:** Fire a CRITICAL `RECONNECT_FAILED` warning at `attempts >= warningThreshold` (configurable, default 7), before `maxAttempts` is reached. Use DB query for deduplication (don't create duplicate warnings). Also push a `CameraEventDTO` to the `camera-alerts` Kafka topic for WebSocket broadcast.

**What I Modified:**
- Identified that the config property `warning-threshold` was incorrectly mapped to `offline-backoff-multiplier` (same property name) — the field had `@Value("${vms.reconnect.offline-backoff-multiplier:2}")` but should be `@Value("${vms.reconnect.warning-threshold:7}")`
- Fixed the property name in the field declaration
- Changed warning trigger condition from `attempts >= maxAttempts` to `attempts >= warningThreshold` so warnings fire earlier (proactive)
- Verified the linter had modified the file structure between my edit attempts — re-read the file and adapted the edit to the linter's modified version
- Added `@Transactional` annotation to the scheduler method (AI generated code without it, but the method modifies DB entities)

**Verification:**
- Checked `WarningRepository` for existing deduplication query pattern — found `findByCameraIdAndWarningTypeAndIsActiveTrueAndAcknowledgedFalse` was already implemented for this exact purpose
- Verified the frontend `RECONNECT_FAILED` handler uses `warningsRefreshRef.current?.()` with optional chaining, because the ref might be null if the WS event arrives before the warnings polling useEffect runs
- Tested warning deduplication logic manually: first reconnect attempt at threshold creates warning, subsequent attempts skip because `findByCameraIdAndWarningTypeAndIsActiveTrueAndAcknowledgedFalse` returns existing warning

---

### Conversation 3: Docker Compose Setup for BE + FE

**Topic:** Create Docker Compose file (`app.yml`) for running VMS PRO on Docker environment.

**AI Generated:** Full `app.yml` with 5 services (db, zookeeper, kafka, videos, be, fe), custom Dockerfiles for BE and FE, updated `application-prod.yml` with env var placeholders.

**Issues Found and Fixed:**

**Issue 1 — Hardcoded IPs in application-prod.yml:**
AI initially suggested using `sed` commands in the Dockerfile to replace hardcoded IPs. I identified this as fragile and instead refactored `application-prod.yml` to use `${ENV_VAR:default}` Spring property placeholders for all infrastructure addresses. This removes the need for build-time sed entirely.

**Issue 2 — videos Dockerfile hardcoded bind IP:**
The original `be/videos/Dockerfile` hardcodes `rtsp://192.168.89.130:9554/cam01` which only works on the original network. In Docker networking, the bind IP must be `0.0.0.0` for cross-container access. I refactored the Dockerfile to generate the FFmpeg script at runtime using env vars (`RTSP_BIND_IP`, `RTSP_PORT`), so the RTSP URL is configurable at container start.

**Issue 3 — BE healthcheck used curl (not in Alpine JRE):**
The BE Dockerfile uses `eclipse-temurin:17-jre-alpine` which does not include `curl`. Added `apk add --no-cache curl ffmpeg` to the runtime stage.

**Issue 4 — videos healthcheck:**
Changed healthcheck from `nc -z localhost 8554` (netcat may not be in Ubuntu) to `ffmpeg -version` (guaranteed available since FFmpeg is installed).

**What I Verified:**
- Kafka advertised listeners: `PLAINTEXT://kafka:29092` (internal) and `PLAINTEXT_HOST://localhost:9092` (external) — confirmed this is the standard pattern for single-broker Kafka in Docker
- MariaDB init.sql is mounted at `/docker-entrypoint-initdb.d/01-init.sql` — verified this is the correct path for MariaDB's auto-init mechanism
- FE nginx config proxies `/api/` and `/ws/` to `http://be:8080` — verified `be` is the correct Docker Compose service name for DNS resolution within the network

---

### Conversation 4: application-prod.yml Environment Variable Refactor

**Topic:** Refactor `application-prod.yml` to support Docker environment variable overrides.

**Original State:** Hardcoded addresses (`192.168.89.130:9092` for Kafka, `rtsp://192.168.89.130:8554` for MediaMTX, etc.)

**AI Proposed:** Update all hardcoded values to `${ENV_VAR:default}` pattern.

**Result:** Updated `application-prod.yml` with Spring property placeholders:
```yaml
spring:
  datasource:
    url: ${SPRING_DATASOURCE_URL:jdbc:mariadb://localhost:3306/vms_pro?...}
    username: ${SPRING_DATASOURCE_USERNAME:root}
    password: ${SPRING_DATASOURCE_PASSWORD:123456}
  kafka:
    bootstrap-servers: ${SPRING_KAFKA_BOOTSTRAP_SERVERS:localhost:9092}
vms:
  stream:
    gateway-url: ${VMS_STREAM_GATEWAY_URL:rtsp://localhost:8554}
    gateway-api: ${VMS_STREAM_GATEWAY_API:http://localhost:9997}
  sfu:
    nodes:
      - ${VMS_SFU_NODES_0:http://localhost:8889}
```

**What I Verified:**
- Spring Boot automatically maps environment variables to nested properties (e.g., `SPRING_KAFKA_BOOTSTRAP_SERVERS` → `spring.kafka.bootstrap-servers`)
- `application.yml` (base) only sets `server.port=8080` and `spring.application.name` — no duplicate keys that would shadow the prod profile overrides
- `vms.sfu.nodes` list uses indexed notation (`VMS_SFU_NODES_0`) — verified this is the correct Spring Boot way to bind list elements from env vars

---

### Conversation 5: Technical Report Documentation (vms-pro-report.md)

**Topic:** Update `be/vms-pro-report.md` with warning system documentation and FPS/resolution real-time update flow.

**AI Generated:** Comprehensive documentation updates including:
- Section 2.2: Real-Time FPS and Resolution Updates (ASCII flow diagram, outbox/Kafka/WebSocket path)
- Section 2.2: High-Latency Warning Generation (batch deduplication, WebSocket push)
- Section 2.5: Monitoring cycle (StreamMonitorScheduler dual-task description)
- Section 2.6: Three configurable constraints with property names
- Section 2.6: Warning System — Proactive Alerts (RECONNECT_FAILED and HIGH_LATENCY with ASCII flow diagrams)
- Section 2.7: Data model updates (`reconnect_failed` warning type, composite index)

**What I Modified:**
- Removed a section on "Monitor Daemon Thread" that was redundant with existing content in Section 2.3
- Added missing `frame-timeout` config (`VMS_STREAM_FRAME_TIMEOUT`) to the configuration section — AI missed this during the prod.yml refactor
- Changed the latency threshold in the report from the dev value (500ms) to the prod default (2000ms) to match `application-prod.yml`
- Added clarification that the `StreamMonitorScheduler` runs on Spring's single-threaded scheduler by default, so the 10s health check and 4s metrics push share a thread but do not overlap due to their periods being non-overlapping multiples

**Verification:**
- Cross-referenced all documented property names against `application-prod.yml` — confirmed all names match
- Verified `application-dev.yml` vs `application-prod.yml` differences: reconnect interval (60s dev / 300s prod), initial delay (30s dev / 60s prod), outbox batch size (100 dev / 200 prod)
- Confirmed the Kafka topic names in the report (`camera-events`, `camera-alerts`) match `KafkaConfig.java` topic creation code

---

## Manual Verification Performed by Candidate

1. **File edit conflicts:** Multiple times, file edits failed because the file had been modified by a linter between edit attempts. I re-read the file and re-applied edits to match the linter's modified version.

2. **Config property mismatch:** In `OfflineCameraReconnectScheduler`, the field `warningThreshold` had `@Value("${vms.reconnect.offline-backoff-multiplier:2}")` — same property as `backoffMultiplier`. This meant warnings would fire at attempt 2 instead of 7. Identified and fixed by reading the actual field declarations.

3. **Optional chaining for null ref:** The `warningsRefreshRef.current?.()` uses optional chaining because the ref is null if the RECONNECT_FAILED WebSocket event arrives before the warnings polling useEffect sets the ref value.

4. **Docker networking verification:** Verified that Docker Compose service names (`db`, `kafka`, `videos`, `be`) are valid DNS hostnames within the `vms-net` network. The BE connects to `rtsp://videos:8554` which resolves to the videos container's IP.

5. **Spring property binding:** Verified that Spring Boot automatically maps env vars to nested YAML properties (underscore-separated env var → hyphen-separated YAML key). Also verified list element binding uses indexed notation (`VMS_SFU_NODES_0` → `vms.sfu.nodes[0]`).

6. **Frontend WebSocket URL:** Verified that the frontend uses `window.location.protocol` to determine `ws://` or `wss://` for WebSocket connection in production. In Docker, the BE is accessed at `http://localhost:8080` (or via nginx on port 80), so the WebSocket connects to the same host at `/ws/monitoring`.

7. **Kafka advertised listeners:** Confirmed that `kafka:29092` (internal) and `localhost:9092` (external) is the standard pattern for single-broker Kafka in Docker, so the BE (internal) uses port 29092 while the developer accesses on port 9092.