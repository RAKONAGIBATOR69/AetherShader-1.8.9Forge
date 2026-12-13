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
        assertFalse(cfg.volumetricCloudsEnabled);
        assertFalse(cfg.waterReflectionsEnabled);
        assertTrue(cfg.renderScale < 1.0f);
    }

    @Test
    public void testHighProfileEnablesFullSuite() {
        AetherConfig cfg = new AetherConfig();
        cfg.applyProfile(QualityProfile.HIGH);

        assertTrue(cfg.ssaoEnabled);
        assertTrue(cfg.shadowsEnabled);
        assertTrue(cfg.bloomEnabled);
        assertTrue(cfg.godRaysEnabled);
        assertTrue(cfg.volumetricCloudsEnabled);
        assertEquals(1024, cfg.shadowResolution);
    }

    @Test
    public void testShadowResolutionSanitization() {
        assertEquals(256, AetherConfig.sanitizeShadowRes(128));
        assertEquals(512, AetherConfig.sanitizeShadowRes(400));
        assertEquals(1024, AetherConfig.sanitizeShadowRes(1000));
        assertEquals(2048, AetherConfig.sanitizeShadowRes(4096));
    }
}
