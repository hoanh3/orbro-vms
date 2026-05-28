# VMS PRO Backend — Architecture Document

## 1. System Context

### What Problem This Service Solves

VMS PRO is a **Video Management System backend** that provides:

- **Camera lifecycle management** — register, update, delete (soft), reconnect IP cameras
- **RTSP stream proxying** — FFmpeg transcodes source RTSP streams into a MediaMTX-compatible format for browser playback
- **Real-time health monitoring** — detects dead FFmpeg processes, auto-retries, pushes CPU/memory metrics
- **Alert management** — creates, acknowledges, and tracks camera warnings with severity levels
- **WebRTC support** — assigns SFU (Selective Forwarding Unit) nodes for low-latency browser playback

### Who Consumes This Service

| Consumer | Protocol | Purpose |
|---|---|---|
| **ReactJS Frontend** (`fe/`) | REST (HTTP) + WebSocket | Camera management UI, real-time status dashboard |
| **Kafka consumers** (internal) | Kafka | Event forwarding to WebSocket clients |
| **SFU Nodes** | RTSP / WebSocket | Pulls transcoded streams from MediaMTX |
| **MediaMTX** | RTSP | Receives FFmpeg-pushed transcoded streams |

The React frontend at `http://localhost:5173` (dev) is the primary consumer. No mobile app or third-party API consumers have been identified.

### Where It Fits in the Larger System

```
┌─────────────────────────────────────────────────────────────────────┐
│                          VMS PRO System                             │
│                                                                     │
│  ┌──────────────┐     REST/WebSocket      ┌────────────────────┐   │
│  │  ReactJS UI  │ ◄─────────────────────► │   VMS Backend      │   │
│  │  (Port 5173) │                          │   (Port 8080)      │   │
│  └──────────────┘                          └─────────┬──────────┘   │
│                                                       │              │
│         ┌─────────────────────────────────────────────┼─────────────┤
│         │                  Internal                   │             │
│         │  ┌─────────────┐                    ┌───────▼───────┐    │
│         │  │   Kafka     │                    │  MariaDB      │    │
│         │  │ camera-events│                   │  vms_pro      │    │
│         │  │ camera-alerts│                   └───────────────┘    │
│         │  └──────┬──────┘                                             │
│         │         │                                                    │
│         │  ┌──────▼──────┐                                            │
│         │  │  Consumer   │ ← Kafka consumer broadcasts to WebSocket   │
│         │  └─────────────┘                                            │
│         │                                                             │
│         │  ┌──────────────────────────────────────────────────────┐  │
│         │  │              External Infrastructure                  │  │
│         │  │  ┌──────────┐  ┌────────────┐  ┌─────────────────┐   │  │
│         │  │  │ MediaMTX │  │   FFmpeg   │  │  SFU Node(s)    │   │  │
│         │  │  │ (RTSP)   │◄─┤ (transcode)│──┤ (WebRTC relay)  │   │  │
│         │  │  └──────────┘  └────────────┘  └─────────────────┘   │  │
│         │  │    Port 8554     subprocess        Port 8889         │  │
│         │  └──────────────────────────────────────────────────────┘  │
│         └────────────────────────────────────────────────────────────┘
└─────────────────────────────────────────────────────────────────────┘
```

This backend is the **central hub** — it orchestrates cameras, transcodes video, manages alerts, and broadcasts state changes. There is no microservices decomposition; everything runs in a single Spring Boot monolith.

## 2. Architecture Style

### Primary Pattern: Layered Architecture

The codebase follows a classic **layered architecture**:

```
Controller Layer   →   Service Layer   →   Repository Layer   →   Database
(REST endpoints)       (business logic)    (Spring Data JPA)      (MariaDB)
```

### Secondary Pattern: Event-Driven (Kafka)

Camera state changes (create, update, delete, status change) are published as events to Kafka topics. A local Kafka consumer re-broadcasts these events over WebSocket to connected frontend clients. This decouples the state mutation from the notification delivery.

### Design Observations

- **No service interfaces for everything** — only `CameraService`, `StreamService`, `KafkaEventService`, `AssignService`, `MetricsService`, and `WarningService` have interfaces. Repository interfaces are standard Spring Data JPA. Controllers talk directly to service implementations (not interfaces in some cases).
- **FFmpeg as a subprocess, not a microservice** — stream transcoding is managed in-process via `ProcessBuilder`. This is a significant design choice: FFmpeg processes are spawned as OS-level child processes managed by `StreamServiceImpl`. This means the backend is NOT stateless — it holds references to live `Process` objects in a `ConcurrentHashMap`.
- **No DTO/Entity separation in responses** — `CameraDTO.fromEntity()` is used to convert, but there is no mapper framework (MapStruct, ModelMapper). Manual builder patterns are used throughout.
- **No global exception handler** — each controller has its own `@ExceptionHandler(RuntimeException.class)`. This is repetitive but simple.
- **Kafka producer is fire-and-forget** — `KafkaEventServiceImpl` wraps sends in try-catch and logs warnings on failure. No retry, no outbox pattern. If Kafka is down, events are lost.

## 3. Component Diagram

```mermaid
flowchart TB
    subgraph Controllers
        CameraController["/api/cameras"]
        WarningController["/api/warnings"]
        AssignController["/play/{cameraCode}"]
    end

    subgraph Services
        CameraServiceImpl["CameraService"]
        StreamServiceImpl["StreamService<br/>(ProcessBuilder / FFmpeg)"]
        WarningServiceImpl["WarningService"]
        KafkaEventService["KafkaEventService"]
        MetricsService["MetricsService<br/>(OSHI)"]
        AssignService["AssignService"]
    end

    subgraph Schedulers
        StreamMonitor["StreamMonitorScheduler<br/>(every 10s)"]
        MetricsPush["MetricsScheduler<br/>(every 4s)"]
        OfflineReconnect["OfflineCameraReconnectScheduler<br/>(configurable)"]
    end

    subgraph Data
        CameraRepo["CameraRepository"]
        CameraLogRepo["CameraLogRepository"]
        WarningRepo["WarningRepository"]
    end

    subgraph External
        MediaMTX["MediaMTX<br/>(RTSP Server)"]
        FFmpeg["FFmpeg Processes<br/>(ConcurrentHashMap)"]
        Kafka["Kafka Broker<br/>camera-events<br/>camera-alerts"]
        WebSocket["WebSocket Clients<br/>(/ws/monitoring)"]
        MariaDB["MariaDB<br/>vms_pro"]
        SFUNodes["SFU Nodes<br/>(WebRTC)"]
    end

    CameraController --> CameraServiceImpl
    WarningController --> WarningServiceImpl
    AssignController --> AssignService

    CameraServiceImpl --> CameraRepo
    CameraServiceImpl --> CameraLogRepo
    WarningServiceImpl --> WarningRepo

    CameraRepo --> MariaDB
    CameraLogRepo --> MariaDB
    WarningRepo --> MariaDB

    CameraServiceImpl --> StreamServiceImpl
    StreamServiceImpl --> FFmpeg
    FFmpeg --> MediaMTX

    CameraServiceImpl --> KafkaEventService
    KafkaEventService --> Kafka

    StreamMonitor --> CameraServiceImpl
    StreamMonitor --> StreamServiceImpl
    MetricsPush --> MetricsService
    MetricsPush --> WebSocket

    Kafka --> WebSocket
    AssignService --> SFUNodes
```

### Process Lifecycle Management (StreamServiceImpl)

```mermaid
flowchart LR
    A["cameraService.startStream()"] --> B["ProcessBuilder<br/>FFmpeg command"]
    B --> C["Process started<br/>(ConcurrentHashMap)"]
    C --> D["FfmpegLatencyMonitor<br/>daemon thread"]
    D -->|FFmpeg stderr| E["Parse fps, latency, errors"]
    E -->|connection refused<br/>timeout| F["StreamMonitorScheduler<br/>(every 10s)"]
    F -->|isAlive() = false| G["cameraService.handleStreamDied()"]
    G -->|recon < 5| H["startStream() again"]
    G -->|recon >= 5| I["status = ERR"]
```

## 4. Data Flow

### 4.1 Critical Flow: Camera Reconnection (Auto-recovery)

```mermaid
sequenceDiagram
    participant StreamMonitor as StreamMonitorScheduler<br/>(every 10s)
    participant StreamService as StreamServiceImpl
    participant FFmpeg as FFmpeg Process
    participant CameraService as CameraServiceImpl
    participant DB as MariaDB
    participant Kafka as Kafka Broker
    participant WebSocket as WebSocket Clients

    StreamMonitor->>StreamService: getRunningStreams()
    StreamService->>FFmpeg: process.isAlive()
    FFmpeg-->>StreamMonitor: false (crashed)

    StreamMonitor->>CameraService: handleStreamDied(cameraCode)

    alt recon < 5
        CameraService->>CameraService: recon++
        CameraService->>CameraService: status = WARN
        CameraService->>DB: cameraRepository.save(camera)
        CameraService->>CameraService: addLog("Thử kết nối lại...")
        CameraService->>Kafka: sendCameraEvent(STATUS_CHANGE)
        Kafka->>WebSocket: broadcast camera-event
        CameraService->>StreamService: startStream()
        StreamService->>FFmpeg: new ProcessBuilder().start()
        Note over FFmpeg: If success → status OK<br/>If fail → next cycle

    else recon >= 5
        CameraService->>CameraService: status = ERR
        CameraService->>DB: cameraRepository.save(camera)
        CameraService->>CameraService: addLog("Mất kết nối hoàn toàn")
        CameraService->>Kafka: sendCameraEvent(STATUS_CHANGE)
    end
```

### 4.2 Critical Flow: Application Startup — Camera Stream Initialization

```mermaid
sequenceDiagram
    participant Spring as Spring Boot
    participant CameraService as CameraServiceImpl
    participant StreamService as StreamServiceImpl
    participant FFmpeg as FFmpeg Process
    participant DB as MariaDB

    Spring->>CameraService: onApplicationReady()
    CameraService->>DB: findByIsActiveTrue()
    Loop for each non-OFF camera
        CameraService->>CameraService: status = WARN
        CameraService->>StreamService: startStream(code, rtspUrl, res, fps)
        StreamService->>FFmpeg: new ProcessBuilder().start()

        alt FFmpeg starts successfully
            Note over FFmpeg: Runs in background
        else FFmpeg fails immediately
            CameraService->>CameraService: markOffline(code, "Failed to launch stream")
        end
    end
```

### 4.3 Critical Flow: Real-time Metrics Push

```mermaid
sequenceDiagram
    participant MetricsScheduler as MetricsScheduler<br/>(every 4s)
    participant MetricsService as MetricsServiceImpl<br/>(OSHI)
    participant WebSocket as MonitoringWebSocketHandler
    participant Clients as Browser Clients

    MetricsScheduler->>WebSocket: getActiveSessionCount()
    alt activeSessions > 0
        MetricsScheduler->>MetricsService: collectMetrics()
        MetricsService->>MetricsService: oshi.cpu.getSystemCpuLoad()
        MetricsService->>MetricsService: oshi.memory.getAvailable()
        MetricsService->>MetricsService: estimateGpuLoad(cpu) ← HEURISTIC
        MetricsService-->>MetricsScheduler: SystemMetricsDTO
        MetricsScheduler->>WebSocket: broadcastMetrics(metrics)
        WebSocket->>Clients: {"type":"metrics","data":{cpu, gpu, mem}}
    end
```

## 5. Database Design

```mermaid
erDiagram
    cameras {
        int id PK
        string code UK "CAM-01, CAM-02..."
        string name
        string status "ok|warn|err|off"
        int fps
        int lat
        int recon
        datetime started_at
        string resolution "1920x1080|..."
        string location
        string rtsp_url
        bool is_active "soft delete"
        datetime created_at
        datetime updated_at
    }

    camera_logs {
        bigint id PK
        string camera_id FK "→ cameras.code"
        datetime timestamp
        string message
    }

    warnings {
        int id PK
        string camera_id "nullable, no FK constraint"
        string warning_type
        string severity
        string message
        bool acknowledged
        bool is_active "soft delete"
        datetime created_at
        datetime updated_at
    }

    cameras ||--o{ camera_logs : "1 camera → N logs"
    cameras ||--o{ warnings : "1 camera → N warnings"
```

### Design Decisions

| Decision | Rationale |
|---|---|
| **`code` as business key (UNIQUE), `id` as technical PK** | `code` is used in URLs (`/api/cameras/CAM-01`) and WebSocket events. Surrogate PK (`id`) is standard JPA, business key is enforced at DB level. |
| **Soft delete via `is_active` boolean** | Never physically delete camera records. Preserves audit history in `camera_logs`. Same pattern for `warnings`. |
| **`camera_logs.camera_id` as string, not FK** | JPA would require querying by numeric ID. CameraService uses string `code` throughout. FK exists at DB level for referential integrity. |
| **`started_at` for uptime calculation** | `CameraDTO.fromEntity()` calculates `uptime` string (e.g., `"04h 12m"`) from `startedAt`. Set when status becomes `OK`, cleared on `ERR`/`OFF`. |
| **`recon` field on Camera** | Tracks consecutive auto-retry attempts. Reset to 0 on successful `OK`, or to 1 on manual reconnect. Threshold of 5 before `ERR`. |
| **No Hibernate `@PrePersist`/`@PreUpdate` on all entities** | Only `Camera` and `Warning` have `@PreUpdate`. `CameraLog` relies on `@Builder.Default` for timestamp. `created_at` is set at Java level, not DB level. |
| **`ddl-auto: none`** | Schema managed via `init.sql`. Hibernate is NOT allowed to create/drop tables. Prevents accidental schema changes. |

## 6. Caching Strategy

### Current State: Caching is DISABLED

`@Cacheable` and `@CacheEvict` annotations are present throughout `CameraServiceImpl` and `WarningServiceImpl`, but **caching is not active** because `spring.cache.type=caffeine` is not set in any YAML file. `CacheConfig` is annotated `@ConditionalOnProperty(name = "spring.cache.type", havingValue = "caffeine")`, so the `CacheManager` bean is never created.

### Defined (but Inactive) Cache Configuration

| Cache Name | Max Size | TTL | Entities Cached |
|---|---|---|---|
| `cameras` | 100 | 60s | Result of `getAllCameras()` |
| `camera-detail` | 500 | 30s | Result of `getCameraById(id)` |
| `warnings` | — | — | Declared in YAML but no `@Cacheable` used |
| `warning-detail` | — | — | Declared in YAML but no `@Cacheable` used |

### Cache Invalidation Strategy

When active, `@CacheEvict(allEntries = true)` is applied to all write methods (create, update, delete, reconnect, status update). This is aggressive but safe — the camera list is small (typically < 100 cameras) so a full evict is acceptable.

### Risk of Stale Data (if caching were enabled)

- **60-second TTL on `cameras` list**: The frontend may show outdated camera statuses for up to 60 seconds after a change. Given that camera status changes are also broadcast via Kafka/WebSocket and trigger `@CacheEvict`, the practical stale window is minimal — the cache is evicted on every write.
- **30-second TTL on `camera-detail`**: Similar — cache miss on next read after eviction.

### Recommendation

Enable caching by adding to `application.yml`:
```yaml
spring:
  cache:
    type: caffeine
```

Or leave it disabled if camera list changes are infrequent and WebSocket events keep the frontend in sync. The current architecture relies on WebSocket for real-time consistency, which makes HTTP-level caching less critical.

## 7. Security Architecture

### Current State: Minimal Security

There is **no authentication or authorization** implemented. All REST endpoints are publicly accessible.

### CORS Configuration

`CorsConfig` restricts cross-origin requests at the filter level:

```java
Allowed Origins:  http://localhost:5173   (Vite dev server)
                  http://localhost:3000   (CRA dev server)
Allowed Methods:  GET, POST, PUT, DELETE, OPTIONS
Allowed Headers:  * (all)
Credentials:      true
Path Pattern:     /api/**
```

`WebSocketConfig` additionally allows `*` (all origins) on `/ws/monitoring`, which overrides the restrictive CORS config for WebSocket connections.

### Sensitive Data Handling

- **Database credentials**: Stored in plain text in `application-dev.yml` and `application-prod.yml` (`password: 123456`). No environment variable substitution is used.
- **RTSP passwords**: If RTSP URLs contain credentials (e.g., `rtsp://user:pass@camera-ip`), they are stored as-is in the `cameras.rtsp_url` column. Not masked in logs or responses.
- **Kafka credentials**: Bootstrap server address stored in YAML. No SASL/SSL configured.
- **FFmpeg binary path**: Configurable via `vms.stream.ffmpeg-path` — could be exploited if untrusted values are injected.

### What is Enforced

| Mechanism | Where | What |
|---|---|---|
| `@Valid` + Bean Validation | Controller params | Request field constraints (@NotBlank, @Size, @Min, @Max) |
| `isActive` filter | Repository methods | All queries filter `isActive = true` |
| RuntimeException 404 | Controller `@ExceptionHandler` | "Camera not found" — no information leakage |
| CORS filter | `CorsConfig` | HTTP-level origin restriction |

### Missing Security Controls

- No JWT, session, or API key authentication
- No authorization (role-based or otherwise)
- No rate limiting
- No input sanitization beyond length constraints
- RTSP URL credentials stored in plain text
- FFmpeg command constructed via string concatenation (ProcessBuilder args) — no shell injection risk since args are passed as a list, but the RTSP URL itself is user-controlled

## 8. Async & Event Architecture

### Kafka Topics

```mermaid
flowchart LR
    subgraph Producers
        CameraService["CameraServiceImpl"]
        CameraServiceImpl["CameraServiceImpl"]
        WarningService["WarningServiceImpl"]
    end

    subgraph Topics
        camera-events["camera-events<br/>partitions=3, replicas=1"]
        camera-alerts["camera-alerts<br/>partitions=1, replicas=1"]
    end

    subgraph Consumers
        CameraEventConsumer["CameraEventConsumer"]
        WebSocket["MonitoringWebSocketHandler"]
    end

    CameraServiceImpl -->|sendCameraEvent()| camera-events
    CameraServiceImpl -->|sendCameraAlert()| camera-alerts
    WarningService -->|potential alert| camera-alerts

    camera-events -->|@KafkaListener<br/>groupId: vms-backend| CameraEventConsumer
    camera-alerts -->|@KafkaListener<br/>groupId: vms-backend| CameraEventConsumer

    CameraEventConsumer -->|broadcastCameraEvent()| WebSocket
    WebSocket -->|TextMessage| Clients["Browser Clients"]
```

### Event Payload Structure

All camera events use `CameraEventDTO`:
```json
{
  "type": "STATUS_CHANGE",    // STATUS_CHANGE | CAMERA_ADDED | CAMERA_REMOVED | CONFIG_UPDATE
  "cameraId": "CAM-01",
  "newStatus": "ok",
  "message": "Kết nối thành công",
  "timestamp": "2026-05-26T10:30:00",
  "camera": { /* full CameraDTO when needed */ }
}
```

### Producer Error Handling

`KafkaEventServiceImpl` wraps sends in try-catch:
```java
try {
    kafkaTemplate.send(topic, key, event);
    log.debug("Sent camera event to Kafka: {}", event.getType());
} catch (Exception e) {
    log.warn("Failed to send Kafka event: {}", e.getMessage());
    // No retry, no outbox, no DLQ
}
```

**Risk**: If Kafka is unavailable, events are logged and discarded. Frontend will not receive real-time updates. The DB state is correct, but the UI may become stale until the next HTTP poll or page refresh.

### Consumer Behavior

`CameraEventConsumer` has no error handling on listener methods. If a malformed message arrives, the Spring Kafka error handler determines behavior (default: logs and continues). No dead-letter queue is configured.

### What Should Happen But Doesn't

The `onCameraAlert()` consumer has a TODO:
```java
// TODO: Implement external notification channels (Telegram, Webhook, Email)
```

Critical alerts (`camera-alerts` topic) are currently only broadcast over WebSocket. No external notification system exists.

## 9. Scalability Considerations

### Current State: Single-Instance Monolith

The backend is designed for single-instance deployment. The primary scalability concern is the **FFmpeg subprocess management**.

### Identified Bottlenecks

| Bottleneck | Impact | Severity |
|---|---|---|
| **FFmpeg processes are in-process** | Each camera spawns a separate FFmpeg process consuming CPU/memory. A machine with 100 cameras running 1080p at 30fps will be CPU-bound by FFmpeg transcoding, not by Spring Boot. | **High** |
| **`ConcurrentHashMap<String, Process>` in StreamServiceImpl** | Stream state is held in JVM memory. If the app crashes, all FFmpeg processes must be manually killed. No persistence of stream state. | **Medium** |
| **`generateNextId()` synchronized counter** | Lazy-initializes from DB, then increments in-memory counter. Only safe for single-instance. Multiple instances would generate duplicate IDs. | **Medium** |
| **No database connection pooling config** | Uses Spring Boot defaults (HikariCP). No `spring.datasource.hikari.*` tuning. Under load, connection exhaustion is possible. | **Low** |
| **Kafka producer is fire-and-forget** | No retries, no outbox, no exactly-once semantics. Under Kafka load, events may be lost. | **Medium** |
| **WebSocket session storage in-memory** | `ConcurrentHashMap.newKeySet()` holds all WebSocket sessions in memory. Works for single-instance, breaks with multiple instances (sessions not shared). | **Medium** |
| **MetricsScheduler always runs** | Even if no WebSocket clients are connected, metrics collection runs every 4 seconds (though it short-circuits before sending). The OSHI `SystemInfo` object is instantiated once in the constructor. | **Low** |

### Recommendations for Scaling

1. **Horizontal scaling (multiple instances)**: Requires shared state for WebSocket sessions (Redis pub/sub or STOMP over Redis) and FFmpeg processes (move FFmpeg to a separate stream node service). The current architecture cannot scale horizontally without modification.

2. **FFmpeg offloading**: For 50+ cameras, move FFmpeg transcoding to a dedicated worker service or Kubernetes sidecar pattern. The backend should only manage metadata and coordinates.

3. **Database connection pooling**: Configure HikariCP `maximum-pool-size`, `minimum-idle`, and `connection-timeout` based on expected concurrency.

4. **Kafka reliability**: Add a transactional outbox pattern or use Spring Kafka's `DeadLetterPublishingRecoverer` for failed messages.

5. **Distributed ID generation**: Replace `generateNextId()` with a database sequence or UUID-based ID if multi-instance is needed.

## 10. Decision Log (ADR-lite)

| Decision | Reason | Trade-off |
|---|---|---|
| **FFmpeg as in-process subprocesses** | Simplicity — no separate service to deploy, manage, or communicate with. Single deployable artifact. | Backend is tightly coupled to OS-level process management. CPU-bound transcoding competes with Spring Boot. Cannot scale horizontally without moving FFmpeg. |
| **Kafka → WebSocket bridge** | Decouples camera state mutations from UI notification delivery. Frontend only needs one persistent connection. | Adds a message broker dependency. If Kafka is slow, WebSocket push is delayed. Fire-and-forget producer means events can be lost on broker outage. |
| **`@ApplicationReadyEvent` for stream init** | Ensures all beans are fully initialized and the database is reachable before starting FFmpeg. | App startup is blocked until all cameras are processed. A camera that fails delays the entire startup. |
| **`@PreDestroy shutdownAll()` for FFmpeg cleanup** | Ensures clean JVM shutdown — no zombie FFmpeg processes left running. | Graceful shutdown takes time (waits for all `Process.destroy()` calls). |
| **Soft delete everywhere** | Preserves audit history, allows recovery, enables "deleted" camera to remain in logs. | Queries must always filter `isActive = true`. Risk of data accumulation if old records are never purged. |
| **`CameraEventDTO.type` as string, not enum** | Flexibility to add new event types without code changes or enum updates. Frontend can handle unknown types gracefully. | No compile-time safety. Typos in type strings are runtime bugs. |
| **`FfmpegLatencyMonitor` uses `@Log4j2`** | May have been copy-pasted from a different project. | Mixed logging frameworks (Logback vs Log4j2) in the same app. Inconsistent configuration. Should be `@Slf4j`. |
| **GPU load is heuristic-based** | No cross-platform GPU monitoring library available. OSHI does not support GPU metrics natively. | GPU load displayed to users is not real data — it uses `cpuLoad * 1.3 + random(-3, +3)`. Can be misleading. |
| **No global exception handler** | Simple — each controller owns its error responses. Minimal framework overhead. | Repetitive code across 3 controllers. No consistent error response format across the API. |
| **`vms.stream.health-check-interval` in seconds, not ms** | Easier for operators to read and configure (10s vs 10000ms). | Must multiply by 1000 in `@Scheduled(fixedRateString = "${prop}000")`. Implicit convention not enforced by type system. |

## 11. Known Technical Debt

### High Priority

1. **No authentication/authorization** — All endpoints are open. Any client can create, update, delete cameras, or acknowledge warnings. This is not acceptable for production.

2. **Kafka producer has no reliability** — Fire-and-forget with no retry, no outbox, no DLQ. Events are silently dropped on Kafka failure. Critical camera alerts can be lost.

3. **FFmpeg processes not externally managed** — FFmpeg is spawned as a child process of the JVM. If the backend OOMs or is killed, all FFmpeg processes become orphans. No process supervision (systemd, supervisord) is configured.

### Medium Priority

4. **`FfmpegLatencyMonitor` uses `@Log4j2`** — Mixed logging framework. Should be converted to `@Slf4j` for consistency.

5. **`streamUrl` always null in CameraDTO** — Declared in DTO but never populated in `fromEntity()`. Frontend expects this field for stream URLs. Currently the frontend must construct URLs differently.

6. **WebSocket sessions are in-memory** — `ConcurrentHashMap.newKeySet()` cannot be shared across multiple app instances. Prevents horizontal scaling of the backend.

7. **No database indexes beyond PK** — Only `camera_logs` has indexes on `camera_id` and `timestamp`. The `cameras.status` column is queried frequently (`findByStatusAndIsActiveTrue`) but has no index. `warnings.is_acknowledged` is queried on every page load but has no index.

8. **No migration tool** — Schema is managed by hand-written `init.sql`. No Flyway or Liquibase. Schema changes require manual SQL execution and coordination.

9. **GPU metrics are fake** — `estimateGpuLoad()` produces heuristic numbers. Should be documented in the UI or replaced with real GPU monitoring (NVML for NVIDIA, etc.).

### Low Priority

10. **No API versioning** — All endpoints are at `/api/cameras`, `/api/warnings`, etc. No `/api/v1/` prefix. Breaking changes will be difficult.

11. **No request/response logging** — No request logging interceptor or response wrapper. Difficult to debug production issues.

12. **No rate limiting** — No protection against burst traffic or abuse.

13. **`@EventListener(ApplicationReadyEvent)` could fail individual cameras** — If one camera's RTSP URL is invalid, the entire startup loop stops. Should catch per-camera and continue.

14. **No integration tests** — No `@SpringBootTest`, no `@DataJpaTest`. No test coverage whatsoever.

15. **`OfflineCameraReconnectScheduler` always tries to restart** — Even if the camera's RTSP URL is permanently unreachable, the scheduler will keep retrying every interval forever. No backoff or max attempts for OFF→WARN transitions.