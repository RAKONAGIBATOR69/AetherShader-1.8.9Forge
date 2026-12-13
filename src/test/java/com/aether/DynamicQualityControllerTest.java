package com.aether;

import com.aether.config.AetherConfig;
import com.aether.performance.DynamicQualityController;
import com.aether.performance.FrameTimeMonitor;
import com.aether.performance.QualityProfile;
import org.junit.Test;

import static org.junit.Assert.*;

public class DynamicQualityControllerTest {

    @Test
    public void testDowngradesOnlyAfterSustainedOverBudget() {
        AetherConfig cfg = new AetherConfig();
        cfg.applyProfile(QualityProfile.BALANCED);
        cfg.dynamicQualityEnabled = true;
        cfg.dynamicTargetFps = 60; // 16.67 ms budget

        FrameTimeMonitor monitor = new FrameTimeMonitor();
        for (int i = 0; i < 60; i++) {
            monitor.recordSampleMs(35.0f); // ~28 FPS, well over budget
        }

        DynamicQualityController ctrl = new DynamicQualityController(QualityProfile.BALANCED);

        // Single short tick must NOT trigger immediate jittery downgrade
        assertFalse(ctrl.update(cfg, monitor, 0.5f));
        assertEquals(QualityProfile.BALANCED, cfg.profile);

        // Sustained > 2.5s over budget must step down once to LOW
        assertTrue(ctrl.update(cfg, monitor, 2.5f));
        assertEquals(QualityProfile.LOW, cfg.profile);

        // Cooldown prevents instant second drop on the very next frame
        assertFalse(ctrl.update(cfg, monitor, 1.0f));
    }

    @Test
    public void testRespectsDisabledAutoScaling() {
        AetherConfig cfg = new AetherConfig();
        cfg.applyProfile(QualityProfile.HIGH);
        cfg.dynamicQualityEnabled = false;

        FrameTimeMonitor monitor = new FrameTimeMonitor();
        for (int i = 0; i < 60; i++) {
            monitor.recordSampleMs(50.0f);
        }

        DynamicQualityController ctrl = new DynamicQualityController(QualityProfile.HIGH);
        assertFalse(ctrl.update(cfg, monitor, 10.0f));
        assertEquals(QualityProfile.HIGH, cfg.profile);
    }
}
