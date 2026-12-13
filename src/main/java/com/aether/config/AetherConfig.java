package com.aether.config;

import com.aether.performance.QualityProfile;
import net.minecraftforge.common.config.Configuration;

import java.io.File;

/**
 * Persistent configuration for AETHER Renderer.
 * All defaults are conservative and safe for legacy Intel HD / OpenGL 2.1 GPUs.
 */
public final class AetherConfig {

    public boolean enabled = true;
    public QualityProfile profile = QualityProfile.LOW;

    // Performance & Dynamic Quality
    public boolean dynamicQualityEnabled = false;
    public int dynamicTargetFps = 45;
    public QualityProfile dynamicMaxProfile = QualityProfile.BALANCED;
    public float renderScale = 1.0f; // 0.50 .. 1.00 for post-process / half-res targets

    // Lighting & Atmosphere
    public boolean lightingEnabled = true;
    public float ambientStrength = 0.35f;
    public float sunLightStrength = 0.75f;
    public boolean ssaoEnabled = false;
    public int ssaoSamples = 6;
    public boolean godRaysEnabled = true;
    public int godRaySamples = 8;
    public boolean moonRaysEnabled = true;
    public boolean lensFlareEnabled = true;
    public boolean fogEnabled = true;
    public float fogDensity = 0.55f;
    public float heightFogStrength = 0.35f;

    // Shadows
    public boolean shadowsEnabled = false;
    public int shadowResolution = 512; // 256, 512, 1024, 2048
    public float shadowDistance = 28.0f;
    public int shadowPcfTaps = 1; // 1 or 4
    public boolean foliageShadowsEnabled = false;

    // Sky & Clouds
    public boolean skyEnabled = true;
    public boolean cloudsEnabled = true;
    public boolean volumetricCloudsEnabled = false;
    public float cloudSpeed = 1.0f;
    public int cloudSteps = 6;

    // Water
    public boolean waterEnabled = true;
    public boolean waterReflectionsEnabled = false;
    public float waterWaveStrength = 0.65f;

    // Vegetation
    public boolean vegetationWindEnabled = true;
    public float windStrength = 0.70f;
    public float windSpeed = 1.00f;

    // Particles & Weather
    public boolean particlesEnabled = true;
    public float particleDensity = 0.60f;
    public int maxCustomParticles = 220;
    public boolean sunbeamDustEnabled = true;
    public boolean fallingLeavesEnabled = true;
    public boolean sparksEnabled = false;

    // Post-processing
    public boolean postProcessEnabled = true;
    public boolean bloomEnabled = false;
    public float bloomIntensity = 0.25f;
    public boolean vignetteEnabled = true;
    public float vignetteIntensity = 0.22f;
    public float gamma = 1.0f;
    public float saturation = 1.06f;
    public float contrast = 1.03f;

    // Diagnostics
    public boolean verboseDiagnostics = false;

    private Configuration forgeConfig;

    public AetherConfig() {
        applyProfile(QualityProfile.LOW);
    }

    public void bindForgeFile(File file) {
        if (file != null) {
            this.forgeConfig = new Configuration(file);
            load();
        }
    }

    public void load() {
        if (forgeConfig == null) {
            return;
        }
        forgeConfig.load();
        sync(false);
        if (forgeConfig.hasChanged()) {
            forgeConfig.save();
        }
    }

    public void save() {
        if (forgeConfig == null) {
            return;
        }
        sync(true);
        if (forgeConfig.hasChanged()) {
            forgeConfig.save();
        }
    }

    private void sync(boolean writeToForge) {
        String catGen = "general";
        String catPerf = "performance";
        String catLight = "lighting";
        String catShadow = "shadows";
        String catEnv = "environment";
        String catPost = "postprocess";

        if (!writeToForge) {
            enabled = forgeConfig.getBoolean("enabled", catGen, enabled, "Master toggle for AETHER Renderer");
            profile = QualityProfile.fromName(forgeConfig.getString("profile", catGen, profile.name(),
                    "Active quality profile: POTATO, LOW, BALANCED, HIGH, CUSTOM"));
            verboseDiagnostics = forgeConfig.getBoolean("verboseDiagnostics", catGen, verboseDiagnostics,
                    "Log full GL extensions and per-pass timings");

            dynamicQualityEnabled = forgeConfig.getBoolean("dynamicQualityEnabled", catPerf, dynamicQualityEnabled,
                    "Automatically step quality down/up to sustain target FPS");
            dynamicTargetFps = forgeConfig.getInt("dynamicTargetFps", catPerf, dynamicTargetFps, 20, 120,
                    "Target FPS for Dynamic Quality controller");
            dynamicMaxProfile = QualityProfile.fromName(forgeConfig.getString("dynamicMaxProfile", catPerf,
                    dynamicMaxProfile.name(), "Ceiling profile for automatic upgrades"));
            renderScale = forgeConfig.getFloat("renderScale", catPerf, renderScale, 0.50f, 1.00f,
                    "Internal post-processing FBO resolution scale");

            lightingEnabled = forgeConfig.getBoolean("lightingEnabled", catLight, lightingEnabled, "Time-of-day atmospheric lighting");
            ambientStrength = forgeConfig.getFloat("ambientStrength", catLight, ambientStrength, 0.0f, 1.0f, "Soft ambient light boost");
            sunLightStrength = forgeConfig.getFloat("sunLightStrength", catLight, sunLightStrength, 0.0f, 1.5f, "Directional sun/moon contrast");
            ssaoEnabled = forgeConfig.getBoolean("ssaoEnabled", catLight, ssaoEnabled, "Half-res Screen-Space Ambient Occlusion");
            ssaoSamples = forgeConfig.getInt("ssaoSamples", catLight, ssaoSamples, 4, 16, "SSAO sample count");
            godRaysEnabled = forgeConfig.getBoolean("godRaysEnabled", catLight, godRaysEnabled, "Screen-space sun shafts");
            godRaySamples = forgeConfig.getInt("godRaySamples", catLight, godRaySamples, 4, 24, "God-ray radial samples");
            moonRaysEnabled = forgeConfig.getBoolean("moonRaysEnabled", catLight, moonRaysEnabled, "Subtle moonlight shafts at night");
            lensFlareEnabled = forgeConfig.getBoolean("lensFlareEnabled", catLight, lensFlareEnabled, "Sun & moon optical glare / lens flare");
            fogEnabled = forgeConfig.getBoolean("fogEnabled", catLight, fogEnabled, "Atmospheric and height fog");
            fogDensity = forgeConfig.getFloat("fogDensity", catLight, fogDensity, 0.0f, 1.5f, "Fog density multiplier");
            heightFogStrength = forgeConfig.getFloat("heightFogStrength", catLight, heightFogStrength, 0.0f, 1.0f, "Low-altitude mist density");

            shadowsEnabled = forgeConfig.getBoolean("shadowsEnabled", catShadow, shadowsEnabled, "Directional shadow map");
            shadowResolution = sanitizeShadowRes(forgeConfig.getInt("shadowResolution", catShadow, shadowResolution, 256, 2048,
                    "Shadow map size: 256, 512, 1024, 2048"));
            shadowDistance = forgeConfig.getFloat("shadowDistance", catShadow, shadowDistance, 12.0f, 64.0f, "Shadow caster radius in blocks");
            shadowPcfTaps = forgeConfig.getInt("shadowPcfTaps", catShadow, shadowPcfTaps, 1, 4, "PCF filter taps (1 or 4)");
            foliageShadowsEnabled = forgeConfig.getBoolean("foliageShadowsEnabled", catShadow, foliageShadowsEnabled,
                    "Include leaves in shadow map (extra CPU cost)");

            skyEnabled = forgeConfig.getBoolean("skyEnabled", catEnv, skyEnabled, "Procedural sky gradient, sun, moon, stars");
            cloudsEnabled = forgeConfig.getBoolean("cloudsEnabled", catEnv, cloudsEnabled, "Procedural clouds");
            volumetricCloudsEnabled = forgeConfig.getBoolean("volumetricCloudsEnabled", catEnv, volumetricCloudsEnabled,
                    "Low-res ray-marched clouds (High profile only)");
            cloudSpeed = forgeConfig.getFloat("cloudSpeed", catEnv, cloudSpeed, 0.0f, 4.0f, "Cloud drift speed multiplier");
            cloudSteps = forgeConfig.getInt("cloudSteps", catEnv, cloudSteps, 4, 16, "Volumetric cloud steps");
            waterEnabled = forgeConfig.getBoolean("waterEnabled", catEnv, waterEnabled, "Animated water ripples & tinting");
            waterReflectionsEnabled = forgeConfig.getBoolean("waterReflectionsEnabled", catEnv, waterReflectionsEnabled,
                    "Screen-space sky/environment water reflection");
            waterWaveStrength = forgeConfig.getFloat("waterWaveStrength", catEnv, waterWaveStrength, 0.0f, 1.5f, "Water surface wave amplitude");
            vegetationWindEnabled = forgeConfig.getBoolean("vegetationWindEnabled", catEnv, vegetationWindEnabled, "Wind-animated foliage & grass");
            windStrength = forgeConfig.getFloat("windStrength", catEnv, windStrength, 0.0f, 2.0f, "Vegetation wind amplitude");
            windSpeed = forgeConfig.getFloat("windSpeed", catEnv, windSpeed, 0.1f, 3.0f, "Vegetation wind speed");
            particlesEnabled = forgeConfig.getBoolean("particlesEnabled", catEnv, particlesEnabled, "Enhanced weather & ambient particles");
            particleDensity = forgeConfig.getFloat("particleDensity", catEnv, particleDensity, 0.1f, 1.5f, "Particle density scaling");
            maxCustomParticles = forgeConfig.getInt("maxCustomParticles", catEnv, maxCustomParticles, 32, 800, "Max pooled AETHER particles");
            sunbeamDustEnabled = forgeConfig.getBoolean("sunbeamDustEnabled", catEnv, sunbeamDustEnabled, "Floating sunbeam dust motes");
            fallingLeavesEnabled = forgeConfig.getBoolean("fallingLeavesEnabled", catEnv, fallingLeavesEnabled, "Biome-tinted falling leaves from tree canopies");
            sparksEnabled = forgeConfig.getBoolean("sparksEnabled", catEnv, sparksEnabled, "Optional subtle ambient light sparks");

            postProcessEnabled = forgeConfig.getBoolean("postProcessEnabled", catPost, postProcessEnabled, "Tone mapping and color grading");
            bloomEnabled = forgeConfig.getBoolean("bloomEnabled", catPost, bloomEnabled, "Subtle bloom pass");
            bloomIntensity = forgeConfig.getFloat("bloomIntensity", catPost, bloomIntensity, 0.0f, 1.0f, "Bloom intensity");
            vignetteEnabled = forgeConfig.getBoolean("vignetteEnabled", catPost, vignetteEnabled, "Subtle edge vignette");
            vignetteIntensity = forgeConfig.getFloat("vignetteIntensity", catPost, vignetteIntensity, 0.0f, 0.8f, "Vignette intensity");
            gamma = forgeConfig.getFloat("gamma", catPost, gamma, 0.7f, 1.5f, "Display gamma");
            saturation = forgeConfig.getFloat("saturation", catPost, saturation, 0.7f, 1.4f, "Color saturation");
            contrast = forgeConfig.getFloat("contrast", catPost, contrast, 0.8f, 1.3f, "Color contrast");
        } else {
            forgeConfig.get(catGen, "enabled", true).set(enabled);
            forgeConfig.get(catGen, "profile", QualityProfile.LOW.name()).set(profile.name());
            forgeConfig.get(catGen, "verboseDiagnostics", false).set(verboseDiagnostics);

            forgeConfig.get(catPerf, "dynamicQualityEnabled", false).set(dynamicQualityEnabled);
            forgeConfig.get(catPerf, "dynamicTargetFps", 45).set(dynamicTargetFps);
            forgeConfig.get(catPerf, "dynamicMaxProfile", QualityProfile.BALANCED.name()).set(dynamicMaxProfile.name());
            forgeConfig.get(catPerf, "renderScale", 1.0f).set(renderScale);

            forgeConfig.get(catLight, "lightingEnabled", true).set(lightingEnabled);
            forgeConfig.get(catLight, "ambientStrength", 0.35f).set(ambientStrength);
            forgeConfig.get(catLight, "sunLightStrength", 0.75f).set(sunLightStrength);
            forgeConfig.get(catLight, "ssaoEnabled", false).set(ssaoEnabled);
            forgeConfig.get(catLight, "ssaoSamples", 6).set(ssaoSamples);
            forgeConfig.get(catLight, "godRaysEnabled", true).set(godRaysEnabled);
            forgeConfig.get(catLight, "godRaySamples", 8).set(godRaySamples);
            forgeConfig.get(catLight, "moonRaysEnabled", true).set(moonRaysEnabled);
            forgeConfig.get(catLight, "lensFlareEnabled", true).set(lensFlareEnabled);
            forgeConfig.get(catLight, "fogEnabled", true).set(fogEnabled);
            forgeConfig.get(catLight, "fogDensity", 0.55f).set(fogDensity);
            forgeConfig.get(catLight, "heightFogStrength", 0.35f).set(heightFogStrength);

            forgeConfig.get(catShadow, "shadowsEnabled", false).set(shadowsEnabled);
            forgeConfig.get(catShadow, "shadowResolution", 512).set(shadowResolution);
            forgeConfig.get(catShadow, "shadowDistance", 28.0f).set(shadowDistance);
            forgeConfig.get(catShadow, "shadowPcfTaps", 1).set(shadowPcfTaps);
            forgeConfig.get(catShadow, "foliageShadowsEnabled", false).set(foliageShadowsEnabled);

            forgeConfig.get(catEnv, "skyEnabled", true).set(skyEnabled);
            forgeConfig.get(catEnv, "cloudsEnabled", true).set(cloudsEnabled);
            forgeConfig.get(catEnv, "volumetricCloudsEnabled", false).set(volumetricCloudsEnabled);
            forgeConfig.get(catEnv, "cloudSpeed", 1.0f).set(cloudSpeed);
            forgeConfig.get(catEnv, "cloudSteps", 6).set(cloudSteps);
            forgeConfig.get(catEnv, "waterEnabled", true).set(waterEnabled);
            forgeConfig.get(catEnv, "waterReflectionsEnabled", false).set(waterReflectionsEnabled);
            forgeConfig.get(catEnv, "waterWaveStrength", 0.65f).set(waterWaveStrength);
            forgeConfig.get(catEnv, "vegetationWindEnabled", true).set(vegetationWindEnabled);
            forgeConfig.get(catEnv, "windStrength", 0.70f).set(windStrength);
            forgeConfig.get(catEnv, "windSpeed", 1.0f).set(windSpeed);
            forgeConfig.get(catEnv, "particlesEnabled", true).set(particlesEnabled);
            forgeConfig.get(catEnv, "particleDensity", 0.60f).set(particleDensity);
            forgeConfig.get(catEnv, "maxCustomParticles", 220).set(maxCustomParticles);
            forgeConfig.get(catEnv, "sunbeamDustEnabled", true).set(sunbeamDustEnabled);
            forgeConfig.get(catEnv, "fallingLeavesEnabled", true).set(fallingLeavesEnabled);
            forgeConfig.get(catEnv, "sparksEnabled", false).set(sparksEnabled);

            forgeConfig.get(catPost, "postProcessEnabled", true).set(postProcessEnabled);
            forgeConfig.get(catPost, "bloomEnabled", false).set(bloomEnabled);
            forgeConfig.get(catPost, "bloomIntensity", 0.25f).set(bloomIntensity);
            forgeConfig.get(catPost, "vignetteEnabled", true).set(vignetteEnabled);
            forgeConfig.get(catPost, "vignetteIntensity", 0.22f).set(vignetteIntensity);
            forgeConfig.get(catPost, "gamma", 1.0f).set(gamma);
            forgeConfig.get(catPost, "saturation", 1.06f).set(saturation);
            forgeConfig.get(catPost, "contrast", 1.03f).set(contrast);
        }
    }

    public static int sanitizeShadowRes(int res) {
        if (res <= 256) return 256;
        if (res <= 512) return 512;
        if (res <= 1024) return 1024;
        return 2048;
    }

    public void applyProfile(QualityProfile target) {
        if (target == null || target == QualityProfile.CUSTOM) {
            this.profile = QualityProfile.CUSTOM;
            return;
        }
        this.profile = target;
        switch (target) {
            case POTATO:
                renderScale = 0.75f;
                lightingEnabled = true;
                ambientStrength = 0.30f;
                sunLightStrength = 0.55f;
                ssaoEnabled = false;
                godRaysEnabled = false;
                moonRaysEnabled = false;
                lensFlareEnabled = false;
                fogEnabled = true;
                fogDensity = 0.45f;
                heightFogStrength = 0.0f;
                shadowsEnabled = false;
                shadowResolution = 256;
                shadowDistance = 16.0f;
                shadowPcfTaps = 1;
                foliageShadowsEnabled = false;
                skyEnabled = true;
                cloudsEnabled = true;
                volumetricCloudsEnabled = false;
                waterEnabled = true;
                waterReflectionsEnabled = false;
                waterWaveStrength = 0.40f;
                vegetationWindEnabled = true;
                windStrength = 0.50f;
                particlesEnabled = true;
                particleDensity = 0.30f;
                maxCustomParticles = 80;
                sunbeamDustEnabled = false;
                fallingLeavesEnabled = false;
                sparksEnabled = false;
                postProcessEnabled = true;
                bloomEnabled = false;
                vignetteEnabled = false;
                break;

            case LOW:
                renderScale = 0.85f;
                lightingEnabled = true;
                ambientStrength = 0.32f;
                sunLightStrength = 0.86f;
                ssaoEnabled = false;
                ssaoSamples = 6;
                godRaysEnabled = true;
                godRaySamples = 14;
                moonRaysEnabled = true;
                lensFlareEnabled = true;
                fogEnabled = true;
                fogDensity = 0.62f;
                heightFogStrength = 0.36f;
                shadowsEnabled = true;
                shadowResolution = 512;
                shadowDistance = 30.0f;
                shadowPcfTaps = 4;
                foliageShadowsEnabled = true;
                skyEnabled = true;
                cloudsEnabled = true;
                volumetricCloudsEnabled = true;
                cloudSteps = 4;
                waterEnabled = true;
                waterReflectionsEnabled = true;
                waterWaveStrength = 0.75f;
                vegetationWindEnabled = true;
                windStrength = 0.90f;
                particlesEnabled = true;
                particleDensity = 0.65f;
                maxCustomParticles = 220;
                sunbeamDustEnabled = true;
                fallingLeavesEnabled = true;
                sparksEnabled = false;
                postProcessEnabled = true;
                bloomEnabled = false;
                vignetteEnabled = true;
                vignetteIntensity = 0.22f;
                break;

            case BALANCED:
                renderScale = 1.0f;
                lightingEnabled = true;
                ambientStrength = 0.36f;
                sunLightStrength = 0.95f;
                ssaoEnabled = true;
                ssaoSamples = 8;
                godRaysEnabled = true;
                godRaySamples = 18;
                moonRaysEnabled = true;
                lensFlareEnabled = true;
                fogEnabled = true;
                fogDensity = 0.68f;
                heightFogStrength = 0.48f;
                shadowsEnabled = true;
                shadowResolution = 1024;
                shadowDistance = 36.0f;
                shadowPcfTaps = 4;
                foliageShadowsEnabled = true;
                skyEnabled = true;
                cloudsEnabled = true;
                volumetricCloudsEnabled = true;
                cloudSteps = 6;
                waterEnabled = true;
                waterReflectionsEnabled = true;
                waterWaveStrength = 0.88f;
                vegetationWindEnabled = true;
                windStrength = 1.0f;
                particlesEnabled = true;
                particleDensity = 0.90f;
                maxCustomParticles = 340;
                sunbeamDustEnabled = true;
                fallingLeavesEnabled = true;
                sparksEnabled = true;
                postProcessEnabled = true;
                bloomEnabled = true;
                bloomIntensity = 0.20f;
                vignetteEnabled = true;
                vignetteIntensity = 0.24f;
                break;

            case HIGH:
                renderScale = 1.0f;
                lightingEnabled = true;
                ambientStrength = 0.38f;
                sunLightStrength = 1.05f;
                ssaoEnabled = true;
                ssaoSamples = 12;
                godRaysEnabled = true;
                godRaySamples = 24;
                moonRaysEnabled = true;
                lensFlareEnabled = true;
                fogEnabled = true;
                fogDensity = 0.72f;
                heightFogStrength = 0.56f;
                shadowsEnabled = true;
                shadowResolution = 2048;
                shadowDistance = 44.0f;
                shadowPcfTaps = 4;
                foliageShadowsEnabled = true;
                skyEnabled = true;
                cloudsEnabled = true;
                volumetricCloudsEnabled = true;
                cloudSteps = 10;
                waterEnabled = true;
                waterReflectionsEnabled = true;
                waterWaveStrength = 1.0f;
                vegetationWindEnabled = true;
                windStrength = 1.15f;
                particlesEnabled = true;
                particleDensity = 1.15f;
                maxCustomParticles = 520;
                sunbeamDustEnabled = true;
                fallingLeavesEnabled = true;
                sparksEnabled = true;
                postProcessEnabled = true;
                bloomEnabled = true;
                bloomIntensity = 0.26f;
                vignetteEnabled = true;
                vignetteIntensity = 0.26f;
                break;

            default:
                break;
        }
    }

    /**
     * Used by DynamicQualityController so it scales heavy GPU/CPU parameters without overwriting
     * master disable switches if user explicitly turned off a feature? Here we scale cleanly via applyProfile.
     */
    public void applyProfilePreservingUserLocks(QualityProfile next) {
        boolean prevShadows = this.shadowsEnabled;
        boolean prevSsao = this.ssaoEnabled;
        boolean prevBloom = this.bloomEnabled;
        applyProfile(next);
        // Never force-enable an effect the user explicitly disabled
        if (!prevShadows && next.ordinal() < QualityProfile.BALANCED.ordinal()) {
            this.shadowsEnabled = false;
        }
        if (!prevSsao) {
            this.ssaoEnabled = false;
        }
        if (!prevBloom) {
            this.bloomEnabled = false;
        }
    }

    public void markCustom() {
        this.profile = QualityProfile.CUSTOM;
    }

    public void resetToDefault() {
        this.enabled = true;
        this.dynamicQualityEnabled = false;
        this.dynamicTargetFps = 45;
        this.dynamicMaxProfile = QualityProfile.BALANCED;
        this.cloudSpeed = 1.0f;
        this.windSpeed = 1.0f;
        this.gamma = 1.0f;
        this.saturation = 1.06f;
        this.contrast = 1.03f;
        applyProfile(QualityProfile.LOW);
        save();
    }
}
