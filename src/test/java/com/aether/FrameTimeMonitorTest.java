package com.aether;

import com.aether.performance.FrameTimeMonitor;
import org.junit.Test;

import static org.junit.Assert.*;

public class FrameTimeMonitorTest {

    @Test
    public void testFpsAndOnePercentLowCalculation() {
        FrameTimeMonitor monitor = new FrameTimeMonitor();
        for (int i = 0; i < 99; i++) {
            monitor.recordSampleMs(10.0f); // 100 FPS
        }
        monitor.recordSampleMs(50.0f); // 1% slow spike -> 20 FPS

        assertTrue(monitor.getSmoothedFps() > 50.0f);
        assertEquals(20.0f, monitor.getOnePercentLowFps(), 1.0f);

        monitor.reset();
        assertEquals(0.0f, monitor.getOnePercentLowFps(), 0.001f);
    }
}
