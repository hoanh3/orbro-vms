# VMS PRO Backend — CLAUDE.md

## 1. Project Overview

**Name**: VMS PRO Backend
**Artifact**: `com.orbro:vms:1.0.0-SNAPSHOT`
**Purpose**: Camera Management & Video Monitoring System — backend service that manages IP cameras, streams RTSP video via FFmpeg/MediaMTX, monitors camera health, tracks metrics, broadcasts events via Kafka+WebSocket, and maintains a warning/alert system.

**Key responsibilities**:
- CRUD operations for cameras (soft delete via `isActive` flag)
- FFmpeg process lifecycle management (start/stop/restart/monitor)
- Camera health monitoring via `StreamMonitorScheduler` (checks FFmpeg process liveness every 10s)
- Automatic reconnection with exponential backoff (max 5 retries via `handleStreamDied`)
- Scheduled reconnection of OFF cameras via `OfflineCameraReconnectScheduler`
- System metrics collection (CPU, GPU heuristic, Memory) pushed via WebSocket every 4s
- Warning/alert creation, acknowledgment, and soft-deletion
- Real-time event broadcasting via Kafka (topics: `camera-events`, `camera-alerts`) consumed and forwarded over WebSocket
- SFU node assignment for WebRTC playback via `/play/{cameraCode}`
- Application startup: auto-starts FFmpeg processes for all non-OFF cameras via `ApplicationReadyEvent`

## 2. Tech Stack

| Component | Version/Details |
|---|---|
| Java | 17 |
| Spring Boot | 3.3.6 |
| Build Tool | Maven (spring-boot-maven-plugin) |
| Database | MariaDB (mariadb-java-client, runtime scope) |
| JPA | Spring Data JPA (Hibernate under the hood) |
| Caching | Caffeine (spring-boot-starter-cache + caffeine) — conditional on `spring.cache.type=caffeine` in YAML |
| Messaging | Spring Kafka (consumer + producer) |
| WebSocket | Spring WebSocket (`MonitoringWebSocketHandler` at `/ws/monitoring`) |
| Metrics | OSHI 6.6.5 (CPU, Memory, GPU heuristic estimation) |
| Validation | spring-boot-starter-validation |
| Lombok | optional=true (excluded from fat JAR) |
| Logging | Logback 1.5.x (via Spring Boot) — configured via `logback-spring.xml` |
| Server Port | 8080 (defined in `application.yml`) |

**Critical logback 1.5.x note**: `%clr(...)` conversion word requires explicit `ConversionRule` registration and is NOT supported out of the box. Use `%highlight()` instead (Spring Boot's built-in color provider). `%wEx` is not a valid conversion word. Async appenders must be declared AFTER the appenders they reference.

## 3. Project Structure

```
com.orbro.vms/
├── VmsApplication.java                    # @SpringBootApplication, @EnableCaching, @EnableScheduling
├── entity/
│   ├── Camera.java                        # Camera entity (cameras table)
│   ├── CameraLog.java                     # Event log entry (camera_logs table)
│   └── Warning.java                       # Warning/alert entity (warnings table)
├── dto/
│   ├── CameraDTO.java                     # Camera response with uptime calculation
│   ├── CameraRegisterRequest.java         # Create camera request (validated)
│   ├── CameraUpdateRequest.java           # Update camera request (all fields optional)
│   ├── CameraEventDTO.java                # Kafka + WebSocket event payload (STATUS_CHANGE, CAMERA_ADDED, etc.)
│   ├── CameraLogDTO.java                  # Log entry for UI
│   ├── SystemMetricsDTO.java              # CPU/GPU/Memory pushed over WebSocket
│   ├── WarningDTO.java                    # Warning response
│   └── WarningCreateRequest.java          # Create warning request
├── constants/
│   ├── CameraStatus.java                  # OK/warn/err/off — state machine
│   ├── CameraResolution.java              # 1920x1080 / 1280x720 / 640x480
│   ├── WarningType.java                   # stream_died, high_latency, connection_lost, etc.
│   └── WarningSeverity.java               # low / medium / high / critical
├── repository/
│   ├── CameraRepository.java              # findByCodeAndIsActiveTrue, findByStatusAndIsActiveTrue
│   ├── CameraLogRepository.java           # findByCameraIdOrderByTimestampDesc (paginated)
│   └── WarningRepository.java             # findUnacknowledged, countByAcknowledgedFalse, etc.
├── service/
│   ├── CameraService.java                 # Interface
│   ├── impl/CameraServiceImpl.java        # CRUD, reconnection logic, @ApplicationReadyEvent init
│   ├── StreamService.java                 # FFmpeg process management interface
│   ├── impl/StreamServiceImpl.java        # ProcessBuilder FFmpeg management, @PreDestroy shutdown
│   ├── KafkaEventService.java             # Send to camera-events and camera-alerts topics
│   ├── impl/KafkaEventServiceImpl.java    # KafkaTemplate producer (key=cameraId)
│   ├── AssignService.java                 # SFU node selection for WebRTC
│   ├── impl/AssignServiceImpl.java        # Random selection from vms.sfu.nodes list
│   ├── MetricsService.java                # OSHI metrics collection
│   ├── impl/MetricsServiceImpl.java       # CPU/Memory via OSHI, GPU is heuristic estimate
│   ├── WarningService.java                # Warning CRUD interface
│   └── impl/WarningServiceImpl.java       # Soft delete via warning.setActive(false)
├── controller/
│   ├── CameraController.java              # /api/cameras** endpoints
│   ├── AssignController.java              # /play/{cameraCode} (no /api prefix, public)
│   └── WarningController.java             # /api/warnings** endpoints
├── scheduler/
│   ├── StreamMonitorScheduler.java        # Checks FFmpeg.isAlive() every 10s
│   ├── MetricsScheduler.java              # Pushes SystemMetricsDTO over WebSocket every 4s
│   ├── OfflineCameraReconnectScheduler.java # Reconnects OFF cameras on configurable interval
│   └── FfmpegLatencyMonitor.java          # Utility thread reading FFmpeg stderr — NOT a Spring bean
├── config/
│   ├── CacheConfig.java                   # Caffeine CacheManager (conditional on spring.cache.type=caffeine)
│   ├── CorsConfig.java                    # CorsFilter for /api/** (localhost:5173, :3000)
│   ├── KafkaConfig.java                   # Topic creation via TopicBuilder
│   └── WebSocketConfig.java               # WebSocketConfigurer for /ws/monitoring
├── kafka/
│   └── CameraEventConsumer.java           # @KafkaListener for camera-events and camera-alerts
└── websocket/
    └── MonitoringWebSocketHandler.java    # TextWebSocketHandler, broadcasts metrics + events
```

### Naming Conventions

- **Entities**: CamelCase (`Camera`, `CameraLog`, `Warning`) → snake_case DB columns (`camera_code`, `is_active`)
- **DTOs**: `{Entity}DTO`, `{Entity}{Action}Request`, `{Entity}{Action}Response`
- **Services**: `{Domain}Service` interface + `impl/{Domain}ServiceImpl` implementation
- **Repositories**: `{Entity}Repository`
- **Controllers**: `{Domain}Controller`
- **Enums**: PascalCase with `@JsonValue` serialized as their `value` string (e.g., `"ok"`, `"1920x1080"`)

## 4. Development Commands

### Build
```bash
cd be
mvn clean package -DskipTests
```

### Run (dev profile — auto-starts all camera streams)
```bash
mvn spring-boot:run -Dspring-boot.run.profiles=dev
# Or via JAR:
java -jar target/vms-1.0.0-SNAPSHOT.jar --spring.profiles.active=dev
```

### Run (prod profile)
```bash
java -jar target/vms-1.0.0-SNAPSHOT.jar --spring.profiles.active=prod
```

### Test
```bash
mvn test
```

### Profiles

| Profile | Purpose | Log Level (com.orbro.vms) | Appenders |
|---|---|---|---|
| `dev` | Local development | DEBUG | Console only |
| `prod` | Production | INFO | File + Error file |
| `default` | No profile specified | DEBUG | Console + File |

### Required Configuration

The base `application.yml` only sets `server.port=8080` and `spring.application.name`. All infrastructure config lives in profile-specific files:

**application-dev.yml** and **application-prod.yml** must provide:
```yaml
spring:
  datasource:
    url: jdbc:mariadb://localhost:3306/vms_pro?useUnicode=true&characterEncoding=utf8mb4
    username: root
    password: 123456
    driver-class-name: org.mariadb.jdbc.Driver
  jpa:
    hibernate:
      ddl-auto: none        # DB schema managed via init.sql, not Hibernate
  kafka:
    bootstrap-servers: <address>
```

**application-prod.yml** sets reconnect interval to 300000ms (5 min); **dev** sets it to 60000ms (1 min).

## 5. Code Conventions

### Lombok Usage

All classes use `@Slf4j` (Logback via Lombok) for `log` field. The only exception is `FfmpegLatencyMonitor` which uses `@Log4j2` (inconsistency — do NOT add Log4j2 elsewhere).

Typical entity pattern:
```java
@Entity @Table(name = "cameras")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Camera {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    @Column(name = "is_active")
    @Builder.Default private boolean isActive = true;
    @PreUpdate public void preUpdate() { this.updatedAt = LocalDateTime.now(); }
}
```

### Exception Handling Strategy

Controllers have a single `@ExceptionHandler(RuntimeException.class)` that returns 404 with `{"error": e.getMessage()}`. Service layer throws `RuntimeException` with descriptive messages (e.g., `"Camera not found: " + id`). There is no global exception handler or custom exception hierarchy.

### Validation Approach

`@Valid` on controller method parameters triggers Bean Validation. DTOs use `@NotBlank`, `@Size`, `@Min`, `@Max`. `CameraUpdateRequest` and most request DTOs have optional fields — null fields are skipped in service layer.

### Logging Conventions

| Level | When to use |
|---|---|
| `log.info` | Startup, camera operations (create/update/delete/reconnect), stream lifecycle, Kafka broadcasts |
| `log.warn` | Warning creation, high latency, max retries reached, camera marked OFF |
| `log.error` | FFmpeg start failure, database errors, stream process failures |
| `log.debug` | Kafka send success, controller-level request details |
| `log.trace` | Metrics collection values |

## 6. Database

**Database**: MariaDB, `vms_pro`, charset `utf8mb4`

**DDL**: Managed via `init.sql` (schema + seed data). JPA `ddl-auto: none` — schema is NOT managed by Hibernate.

### Tables

**cameras**: `id` (PK, AUTO_INCREMENT), `code` (UNIQUE, VARCHAR(50), business key e.g. `CAM-01`), `name`, `status` (VARCHAR(20), DEFAULT `off`), `fps`, `lat`, `recon` (reconnection attempt counter), `started_at` (TIMESTAMP, set when status becomes OK), `resolution` (VARCHAR(20)), `location`, `rtsp_url`, `is_active` (TINYINT(1), soft delete), `created_at`, `updated_at`

**camera_logs**: `id` (PK, BIGINT), `camera_id` (VARCHAR(50), FK → cameras.code ON DELETE CASCADE), `timestamp`, `message`. Indexes on `camera_id` and `timestamp`.

**warnings**: `id` (PK, AUTO_INCREMENT), `camera_id` (VARCHAR(50), nullable), `warning_type` (VARCHAR(30)), `severity` (VARCHAR(20)), `message`, `is_acknowledged` (TINYINT(1)), `is_active` (TINYINT(1), soft delete), `created_at`, `updated_at`

### Soft Delete Pattern

All three entities use a boolean `isActive` field. Deletes are soft (`entity.setActive(false)`) — records remain in DB. Queries always filter `isActive = true` (via `findByIsActiveTrue()` repository methods). **Important**: `Camera` uses `isActive` with getter `isActive()` and setter `setActive(boolean)`. Do NOT use `setIsActive()`.

## 7. External Integrations

### MediaMTX (RTSP Gateway)

**StreamServiceImpl** spawns FFmpeg subprocesses that push transcoded video to MediaMTX:
```
ffmpeg -rtsp_transport tcp -i <rtspUrl> -vf scale=<W>:<H>,fps=<N> \
  -c:v libx264 -preset veryfast -tune zerolatency -f rtsp <gatewayUrl>/<cameraPath>
```
Config: `vms.stream.gateway-url` (default: `rtsp://localhost:8554/`), `vms.stream.ffmpeg-path` (default: `ffmpeg`)

### Kafka

**Topics** (created by `KafkaConfig`):
- `camera-events` — partitions=3, replicas=1 — general camera events (add/update/delete/status change)
- `camera-alerts` — partitions=1, replicas=1 — critical alerts (unimplemented: Telegram/Webhook/Email TODO)

**Producer**: `KafkaEventServiceImpl` uses `KafkaTemplate` with `cameraId` as message key for partitioning.

**Consumer**: `CameraEventConsumer` (groupId: `vms-backend`) consumes both topics and broadcasts to WebSocket clients.

### WebSocket

Endpoint: `/ws/monitoring` — `MonitoringWebSocketHandler` pushes:
- `"metrics"` type: `SystemMetricsDTO` (CPU/GPU/Mem) every 4 seconds (only when `activeSessionCount > 0`)
- `"camera-event"` type: `CameraEventDTO` consumed from Kafka

### SFU (WebRTC)

`AssignServiceImpl` returns a random SFU node URL from `vms.sfu.nodes` config, with path `/<cameraCode>` (e.g., `/cam01` for `CAM-01`). The `/play/{cameraCode}` endpoint has no `/api` prefix and is public-facing.

### Cache

Caffeine cache is conditional (only active when `spring.cache.type=caffeine` in YAML). Cache names defined: `cameras` (maxSize=100, 60s TTL) and `camera-detail` (maxSize=500, 30s TTL). `application-dev.yml` and `application-prod.yml` declare these but do NOT set `spring.cache.type=caffeine`, so **caching is currently disabled**. The `@Cacheable` and `@CacheEvict` annotations are in place and will activate automatically once the property is set.

## 8. Important Business Rules

### Camera Status State Machine

```
OFF → (OfflineCameraReconnectScheduler or manual reconnect)
  → WARN (recon=1)
  → (StreamMonitorScheduler checks FFmpeg.isAlive every 10s)
  → FFmpeg dies: if recon < 5 → WARN (recon++), auto-restart; else → ERR
  → FFmpeg succeeds: OK (recon=0, startedAt=now)

ERR → (manual reconnect via reconnectCamera or reconnectAll)
  → WARN (recon=1)
```

**Rules**:
- `recon` field tracks consecutive reconnection attempts. Reset to 0 on success (`OK`) or manual reconnect.
- Max 5 auto-retry attempts before marking `ERR`. Manual reconnect resets counter to 1.
- `OFF` cameras are NOT auto-restarted by `StreamMonitorScheduler` (only by `OfflineCameraReconnectScheduler`).
- On app startup (`ApplicationReadyEvent`), all non-OFF cameras auto-start their FFmpeg processes.
- `initStreams()` sets `warn` status before starting; actual status determined by FFmpeg success/failure.

### ID Generation

Camera codes are generated as `CAM-01`, `CAM-02`, etc. via `synchronized generateNextId()` — reads max existing ID from DB on first call (lazy), then increments in-memory counter. This is safe for single-instance deployments.

### Latency Tracking

Latency is read from FFmpeg stderr by `FfmpegLatencyMonitor` via:
- `pts_time` from `Parsed_showinfo` filter (preferred): `currentTime - ptsSeconds * 1000`
- `out_time_us` from `-progress pipe:2` fallback: `(wallElapsed - streamElapsed) * 1000`

`MetricsScheduler` does NOT track per-camera latency — it only collects system-wide CPU/Memory.

### Warning System

- Warnings are soft-deleted (`isActive=false`) — `WarningServiceImpl.deleteWarning()` calls `warning.setActive(false)`
- Acknowledgment is a boolean toggle — no timestamp or user tracking
- `getUnacknowledgedCount()` used by frontend for badge count
- `createWarning()` can be called with a `cameraId` (linked) or null (system-level)

## 9. Testing Strategy

No test files currently exist. When adding tests:
- Use `@SpringBootTest` for integration tests
- Use `@MockBean` for Kafka, WebSocket, StreamService, and CameraRepository in service tests
- Use `@DataJpaTest` for repository tests against an in-memory DB (H2)
- Naming convention: `{Class}Test.java` or `{Class}ServiceTest.java`