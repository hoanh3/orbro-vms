# VMS PRO — System Report
## Báo cáo Hệ thống Quản lý Camera và Streaming Video

**English Summary:** VMS PRO is a camera monitoring and streaming system built with Spring Boot (BE) + React (FE), supporting up to 32 simultaneous RTSP streams via FFmpeg. The system features real-time health monitoring with WebSocket updates, automatic reconnection with exponential backoff, per-channel FPS control, latency tracking, and a grid-based web interface. The Docker deployment includes MariaDB, Kafka, and an RTSP stream simulator.

---

## 1. System Architecture

```
┌─────────────────────────────────────────────────────────────────┐
│                        Frontend (React)                         │
│   WebSocket (/ws/monitoring) ←── metrics/events (CPU/latency)  │
│   REST API (/api/cameras, /api/warnings)                       │
│   iframe ←── SFU/WebRTC URL (GET /play/{cameraCode})           │
└──────────────────────────┬──────────────────────────────────────┘
                           │ HTTP / WebSocket
┌──────────────────────────▼──────────────────────────────────────┐
│                     Backend (Spring Boot)                       │
│  ┌──────────────┐  ┌──────────────┐  ┌───────────────────────┐  │
│  │   REST API   │  │  WebSocket   │  │  StreamServiceImpl    │  │
│  │  Controller  │  │   Handler    │  │  (FFmpeg process mgmt)│  │
│  └──────┬───────┘  └──────┬───────┘  └───────────┬───────────┘  │
│         │                 │                      │              │
│  ┌──────▼─────────────────▼──────────────────────▼───────────┐  │
│  │                    Service Layer                          │  │
│  │  CameraService │ MetricsService │ WarningService │ Kafka  │  │
│  └──────┬─────────────────────────────────────────┬─────────┘  │
│         │              Persistence                 │            │
│  ┌──────▼─────────────────────────────────────────▼─────────┐  │
│  │                    MariaDB (vms_pro)                     │  │
│  │         cameras │ camera_logs │ warnings │ outbox_events │  │
│  └───────────────────────────────────────────────────────────┘  │
│  ┌───────────────────────────────────────────────────────────┐  │
│  │              StreamServiceImpl (per-camera)               │  │
│  │  Process: ffmpeg -i <rtspUrl> -vf scale,fps -c:v libx264 │  │
│  │            -preset veryfast -tune zerolatency -f rtsp    │  │
│  │            <gatewayUrl>/<camPath>                         │  │
│  │  FfmpegLatencyMonitor daemon thread per camera           │  │
│  └──────┬────────────────────────────────────────────────────┘  │
│         │ RTSP (TCP)                                             │
└─────────▼────────────────────────────────────────────────────────┘
                           │
┌──────────────────────────▼──────────────────────────────────────┐
│                  MediaMTX (RTSP Gateway)                        │
│           RTSP push from BE (rtsp://gateway:8554)               │
│           RTSP serve for clients (port 8554)                    │
│           WebRTC (port 8889) for browser playback               │
└──────────────────────────┬──────────────────────────────────────┘
                           │ RTSP (TCP)
┌──────────────────────────▼──────────────────────────────────────┐
│              Videos Container (FFmpeg Loop-Play)                │
│  ffmpeg -re -stream_loop -1 -i <mp4> ... rtsp://videos:8554/   │
│           6 RTSP streams: cam01, cam02, ..., cam06             │
└─────────────────────────────────────────────────────────────────┘
```

### Component Responsibilities

| Component | Role | Tech |
|---|---|---|
| Videos Container | Simulates IP cameras by loop-playing MP4 files as RTSP streams | FFmpeg on Ubuntu |
| MediaMTX | RTSP gateway — accepts RTSP push from BE, serves RTSP/WebRTC to clients | MediaMTX |
| VMS Backend | Pulls RTSP, transcodes, monitors health, serves REST/WebSocket API | Spring Boot 3.3.6 + Java 17 |
| VMS Frontend | Displays grid view, receives real-time updates via WebSocket | React 19 + Vite |
| MariaDB | Stores cameras, logs, warnings, outbox events | MariaDB 10.11 |
| Kafka | Event bus for camera events and alerts (outbox pattern) | Kafka 7.7 + Zookeeper |

---

## 2. Core Design Decisions

### 2.1 Stream Processing Method

Each camera is managed by a dedicated **FFmpeg subprocess** and **daemon monitor thread**. The subprocess pulls from an RTSP URL, decodes frames, and re-pushes as transcoded H.264 RTSP to the gateway. The monitor thread reads decoded frame PTS (Presentation Timestamp) from FFmpeg's `-progress pipe:2` output to compute latency without adding overhead to the video path.

```java
// StreamServiceImpl.startStream — atomic process swap
Process newProcess = runningStreams.compute(cameraCode, (code, existing) -> {
    if (existing != null && existing.isAlive()) existing.destroyForcibly();
    return startFfmpegProcess(code, rtspUrl, resolution, fps);
});
```

**Why subprocess per camera?** FFmpeg is inherently single-process. Keeping one process per camera isolates failures — a crashed FFmpeg for one stream does not affect others. `ConcurrentHashMap.compute()` provides atomic swap (stop old + start new) to prevent race conditions on stream restart.

### 2.2 Concurrency Model

- **BE thread pool**: Spring Boot default (Tomcat NIO, ~200 threads) handles HTTP/WebSocket requests.
- **Per-camera threads**: One FFmpeg process + one `FfmpegLatencyMonitor` daemon thread per active camera.
- **Scheduler threads**: Spring `@Scheduled` runs on a single threaded executor by default. `StreamMonitorScheduler` (10s) and `MetricsScheduler` (4s) share the scheduler thread but do not overlap due to their periods.
- **Max capacity**: In-memory `ConcurrentHashMap` limits scale to single JVM (~32 cameras at 720p/30fps on 4-core CPU).

### 2.3 Latency Measurement

```java
// FfmpegLatencyMonitor — reads PTS from -progress pipe:2
// Primary: pts_time from Parsed_showinfo filter
// Fallback: out_time_us from -progress pipe:2
long latencyMs = System.currentTimeMillis() - (ptsSeconds * 1000);
```

Latency is pushed to WebSocket clients every 10 seconds via `StreamMonitorScheduler.broadcastLatency()`. This bypasses Kafka (which is used for durable events) because latency is high-frequency and does not need durability guarantees.

### 2.4 FPS Control Per Grid Cell

FPS is controlled via FFmpeg's `-vf fps=<N>` filter applied at stream start or restart. When the user adjusts FPS in the UI, the backend calls `PUT /api/cameras/{id}` with the new FPS value, which triggers `streamService.restartStream()` to stop the current FFmpeg process and start a new one with the updated filter. This is **not** zero-downtime — there is a brief interruption during process swap (atomic via `ConcurrentHashMap.compute`).

### 2.5 Health Monitoring & Auto-Reconnect

- **FFmpeg liveness check**: `StreamMonitorScheduler` runs every 10s, calls `process.isAlive()` for each camera.
- **In-stream reconnection** (`handleStreamDied`): If FFmpeg dies while stream is running (status != OFF), retry up to 5 times with 10s backoff between attempts.
- **OFF camera reconnection** (`OfflineCameraReconnectScheduler`): Runs every 5 minutes (prod) / 1 minute (dev), attempts reconnection for OFF cameras with exponential backoff (`2^attempts` minutes). Fires `RECONNECT_FAILED` CRITICAL warning at attempt 7 of 10.

### 2.6 Warning / Event System

- **Outbox pattern**: Events written to `outbox_events` table in the same DB transaction as business data, then polled and published to Kafka by `OutboxPoller`.
- **Deduplication**: `HIGH_LATENCY` warnings use batch `IN` query to check existing active warnings before creating new ones. `RECONNECT_FAILED` uses single-record query.
- **Real-time push**: Warning events consumed from Kafka `camera-alerts` topic and broadcast over WebSocket.

---

## 3. Operational & Scalability Considerations

### 3.1 Stream Interruption Handling

When FFmpeg dies unexpectedly:
1. `StreamMonitorScheduler` detects `process.isAlive() == false`
2. If `status != OFF`, calls `handleStreamDied` → sets WARN status, starts retry loop
3. After 5 failed retries, marks ERR
4. Camera log records event: message, timestamp, attempt count
5. `RECONNECT_FAILED` warning created if offline scheduler reaches attempt 7

### 3.2 FFmpeg Process Hang

If FFmpeg becomes unresponsive (still alive but not producing frames):
- `FfmpegLatencyMonitor` detects via **frame timeout** (default: 15s of no new PTS data)
- Logs `No frames received for X seconds` and marks stream as ERR
- Does NOT automatically restart — requires manual reconnect or OFF→WARN transition

### 3.3 Bottleneck Analysis: 8 → 80 Channels

The first bottleneck when scaling from 8 to 80 cameras is **CPU decoding capacity**:

1. **FFmpeg H.264 decode is single-threaded per stream** — each 720p/30fps stream requires ~1 CPU core. At 32+ streams, CPU saturates.
2. **Browser MediaMSE limit** — modern browsers struggle with >6–8 concurrent `<video>` elements. Beyond this, consider pagination or reducing grid size.
3. **WebSocket single-connection model** — one WS connection handles all events/metrics. At 80 cameras with 10s latency updates, message throughput is ~8 msg/s, which is manageable, but frame rendering in the browser may be the limit.
4. **Database connection pool** — HikariCP default max pool is 10. With 80 cameras + multiple schedulers, consider increasing `spring.datasource.hikari.maximum-pool-size`.
5. **JVM heap** — each FFmpeg subprocess holds decoded buffer in native memory (not JVM heap). Monitor via `NativeMemoryTracking` or OS-level tools.

### 3.4 Scaling Strategy

| Scale | Approach | Notes |
|---|---|---|
| 1–32 cameras | Single BE instance, in-memory maps | Current implementation |
| 32–128 cameras | Increase BE JVM heap, add FFmpeg resource limits | Monitor CPU/frame timeout closely |
| 128+ cameras | Horizontal scaling: BE stateless, shared DB, Kafka partitioning by camera group | Requires removing in-memory `ConcurrentHashMap` → Redis/DB-backed camera state |

### 3.5 Memory Growth

`FfmpegLatencyMonitor` daemon threads hold references to the `ConcurrentHashMap<LatencySnapshot>`. Memory is bounded by the map size (one entry per active camera). Latency snapshots are small POJOs (~100 bytes each). For 32 cameras, total snapshot memory is negligible (~3KB).
