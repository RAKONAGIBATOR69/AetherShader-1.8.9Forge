package com.aether;

import com.aether.config.AetherConfig;
import com.aether.performance.QualityProfile;
import org.junit.Test;

import static org.junit.Assert.*;

public class QualityProfileTest {

    @Test
    public void testPotatoProfileDisablesExpensiveEffects() {
        AetherConfig cfg = new AetherConfig();
        cfg.applyProfile(QualityProfile.POTATO);

        assertFalse(cfg.ssaoEnabled);
        assertFalse(cfg.shadowsEnabled);
        assertFalse(cfg.bloomEnabled);
        assertFalse(cfg.godRaysEnabled);
        assertFalse(cfg.moonRaysEnabled);
        assertFalse(cfg.lensFlareEnabled);
        assertFalse(cfg.volumetricCloudsEnabled);
        assertFalse(cfg.waterReflectionsEnabled);
        assertFalse(cfg.fallingLeavesEnabled);
        assertTrue(cfg.renderScale < 1.0f);
    }

    @Test
    public void testLowProfileBalancesVisualsForWeakPcs() {
        AetherConfig cfg = new AetherConfig();
        cfg.applyProfile(QualityProfile.LOW);

        assertTrue(cfg.skyEnabled);
        assertTrue(cfg.volumetricCloudsEnabled);
        assertEquals(4, cfg.cloudSteps);
        assertTrue(cfg.godRaysEnabled);
        assertTrue(cfg.moonRaysEnabled);
        assertTrue(cfg.lensFlareEnabled);
        assertTrue(cfg.shadowsEnabled);
        assertEquals(512, cfg.shadowResolution);
        assertTrue(cfg.waterReflectionsEnabled);
        assertTrue(cfg.fallingLeavesEnabled);
    }

    @Test
    public void testHighProfileEnablesFullSuite() {
        AetherConfig cfg = new AetherConfig();
        cfg.applyProfile(QualityProfile.HIGH);

        assertTrue(cfg.ssaoEnabled);
        assertTrue(cfg.shadowsEnabled);
        assertTrue(cfg.foliageShadowsEnabled);
        assertTrue(cfg.bloomEnabled);
        assertTrue(cfg.godRaysEnabled);
        assertTrue(cfg.moonRaysEnabled);
        assertTrue(cfg.lensFlareEnabled);
        assertTrue(cfg.volumetricCloudsEnabled);
        assertTrue(cfg.waterReflectionsEnabled);
        assertTrue(cfg.fallingLeavesEnabled);
        assertEquals(2048, cfg.shadowResolution);
    }

    @Test
    public void testShadowResolutionSanitization() {
        assertEquals(256, AetherConfig.sanitizeShadowRes(128));
        assertEquals(512, AetherConfig.sanitizeShadowRes(400));
        assertEquals(1024, AetherConfig.sanitizeShadowRes(1000));
        assertEquals(2048, AetherConfig.sanitizeShadowRes(4096));
    }
}
