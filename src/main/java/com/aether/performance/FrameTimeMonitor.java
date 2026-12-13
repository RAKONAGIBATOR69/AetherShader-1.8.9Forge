package com.aether.performance;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Tracks frame times, smoothed FPS, 1% low frame rate, and per-pass CPU timings
 * using fixed-size ring buffers (zero per-frame allocations).
 */
public final class FrameTimeMonitor {

    private static final int HISTORY_SIZE = 120;

    private final float[] frameTimesMs = new float[HISTORY_SIZE];
    private final float[] sortedScratch = new float[HISTORY_SIZE];
    private final Map<String, Float> passCpuTimesMs = new LinkedHashMap<String, Float>();

    private int cursor = 0;
    private int count = 0;
    private long lastFrameStartNs = 0L;
    private float emaFrameTimeMs = 16.67f;
    private float lastFrameTimeMs = 16.67f;
    private float aetherOverheadMs = 0.0f;
    private long aetherBeginNs = 0L;

    public void beginFrame() {
        long now = System.nanoTime();
        if (lastFrameStartNs != 0L) {
            float dtMs = (now - lastFrameStartNs) / 1_000_000.0f;
            if (dtMs > 0.1f && dtMs < 2000.0f) {
                lastFrameTimeMs = dtMs;
                frameTimesMs[cursor] = dtMs;
                cursor = (cursor + 1) % HISTORY_SIZE;
                if (count < HISTORY_SIZE) {
                    count++;
                }
                emaFrameTimeMs = emaFrameTimeMs * 0.90f + dtMs * 0.10f;
            }
        }
        lastFrameStartNs = now;
    }

    /**
     * Records an explicit frame delta in milliseconds (primarily for deterministic unit testing).
     */
    public void recordSampleMs(float dtMs) {
        if (dtMs <= 0.05f || dtMs > 5000.0f) {
            return;
        }
        lastFrameTimeMs = dtMs;
        frameTimesMs[cursor] = dtMs;
        cursor = (cursor + 1) % HISTORY_SIZE;
        if (count < HISTORY_SIZE) {
            count++;
        }
        emaFrameTimeMs = emaFrameTimeMs * 0.90f + dtMs * 0.10f;
    }

    public void beginAetherPass() {
        aetherBeginNs = System.nanoTime();
    }

    public void endAetherPass() {
        if (aetherBeginNs != 0L) {
            float ms = (System.nanoTime() - aetherBeginNs) / 1_000_000.0f;
            aetherOverheadMs = aetherOverheadMs * 0.85f + ms * 0.15f;
        }
    }

    public void recordPassTime(String passName, float durationMs) {
        passCpuTimesMs.put(passName, Float.valueOf(durationMs));
    }

    public float getLastFrameTimeMs() {
        return lastFrameTimeMs;
    }

    public float getSmoothedFrameTimeMs() {
        return emaFrameTimeMs;
    }

    public float getSmoothedFps() {
        return emaFrameTimeMs > 0.05f ? (1000.0f / emaFrameTimeMs) : 0.0f;
    }

    public float getAetherOverheadMs() {
        return aetherOverheadMs;
    }

    /**
     * Estimates 1% low FPS (99th percentile worst frame time in the sliding window).
     */
    public float getOnePercentLowFps() {
        if (count == 0) {
            return 0.0f;
        }
        System.arraycopy(frameTimesMs, 0, sortedScratch, 0, count);
        // Insertion sort on <=120 elements avoids Arrays.sort allocations
        for (int i = 1; i < count; i++) {
            float key = sortedScratch[i];
            int j = i - 1;
            while (j >= 0 && sortedScratch[j] > key) {
                sortedScratch[j + 1] = sortedScratch[j];
                j--;
            }
            sortedScratch[j + 1] = key;
        }
        int idx = Math.min(count - 1, Math.max(0, (int) Math.floor(count * 0.99f)));
        float p99Ms = sortedScratch[idx];
        return p99Ms > 0.05f ? (1000.0f / p99Ms) : 0.0f;
    }

    public Map<String, Float> getPassCpuTimesMs() {
        return passCpuTimesMs;
    }

    public void reset() {
        cursor = 0;
        count = 0;
        lastFrameStartNs = 0L;
        emaFrameTimeMs = 16.67f;
        lastFrameTimeMs = 16.67f;
        aetherOverheadMs = 0.0f;
        passCpuTimesMs.clear();
    }
}
