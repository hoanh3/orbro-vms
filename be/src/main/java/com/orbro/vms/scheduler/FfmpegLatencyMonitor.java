package com.orbro.vms.scheduler;

import com.orbro.vms.dto.LatencySnapshot;
import lombok.extern.slf4j.Slf4j;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
public class FfmpegLatencyMonitor {

    private final String cameraCode;
    private final Map<String, LatencySnapshot> statsMap;

    private volatile double latencyMs = 0;
    private volatile double fps = 0;
    private volatile long frameCount = 0;
    private volatile String status = "STARTING";
    private volatile boolean stopped = false;

    private InputStreamReader inputStream;

    // Cho -progress pipe:2
    private double startStreamSec = -1;
    private long startWallMs = -1;

    // Patterns
    private static final Pattern OUT_TIME =
            Pattern.compile("out_time_us=(\\d+)");
    private static final Pattern FPS =
            Pattern.compile("fps=(\\d+\\.?\\d*)");
    private static final Pattern FRAME =
            Pattern.compile("^frame=(\\d+)$");

    public FfmpegLatencyMonitor(String cameraCode, Map<String, LatencySnapshot> statsMap) {
        this.cameraCode = cameraCode;
        this.statsMap = statsMap;
    }

    public void startMonitoring(Process process) {
        Thread t = new Thread(() -> {
            try {
                inputStream = new InputStreamReader(process.getErrorStream());
                try (BufferedReader reader = new BufferedReader(inputStream)) {
                    String line;
                    while (!stopped && (line = reader.readLine()) != null) {
                        parseLine(line);
                    }
                }
                // Process exited — update status (only if not stopped intentionally)
                if (!stopped) {
                    status = "STOPPED";
                    publishStats();
                }
            } catch (IOException e) {
                if (!stopped) {
                    status = "ERROR: " + e.getMessage();
                    publishStats();
                }
            } finally {
                statsMap.remove(cameraCode);
            }
        });
        t.setDaemon(true);
        t.setName("ffmpeg-latency-" + cameraCode);
        t.start();
    }

    /**
     * Stop the monitor thread. Closes the error stream to unblock the readLine() call,
     * then waits for the thread to finish. After stop(), no further stats are published.
     */
    public void stop() {
        stopped = true;
        if (inputStream != null) {
            try {
                inputStream.close();
            } catch (IOException e) {
                log.debug("Error closing input stream for monitor {}", cameraCode);
            }
        }
    }

    private void parseLine(String line) {
        Matcher m;

        // --- Từ -progress pipe:2 ---
        if ((m = OUT_TIME.matcher(line)).find()) {
            double outSec = Long.parseLong(m.group(1)) / 1_000_000.0;
            if (startStreamSec < 0) {
                startStreamSec = outSec;
                startWallMs = System.currentTimeMillis();
            } else {
                double wallElapsed =
                        (System.currentTimeMillis() - startWallMs) / 1000.0;
                double streamElapsed = outSec - startStreamSec;
                latencyMs = (wallElapsed - streamElapsed) * 1000;
            }
            status = "RUNNING";
        }

        if ((m = FPS.matcher(line)).find())
            fps = Double.parseDouble(m.group(1));

        if ((m = FRAME.matcher(line)).find())
            frameCount = Long.parseLong(m.group(1));

        // Phát hiện lỗi
        if (line.contains("Connection refused")
                || line.contains("No route to host")
                || line.contains("Connection timed out")
                || line.contains("Server returned 4xx")) {
            status = "DISCONNECTED";
        }

        if (line.contains("Invalid data found")
                || line.contains("Connection closed")) {
            status = "ERROR";
        }

        // Publish stats periodically — only when we have meaningful data
        if (status.equals("RUNNING") || status.equals("DISCONNECTED") || status.equals("ERROR")) {
            publishStats();
        }
    }

    private void publishStats() {
        if (statsMap == null || stopped) return;
        LatencySnapshot snapshot = LatencySnapshot.builder()
                .cameraCode(cameraCode)
                .latencyMs(latencyMs)
                .fps(fps)
                .frameCount(frameCount)
                .status(status)
                .build();
        statsMap.put(cameraCode, snapshot);
    }
}