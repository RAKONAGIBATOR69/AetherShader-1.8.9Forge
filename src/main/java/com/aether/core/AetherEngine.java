package com.aether.core;

import com.aether.config.AetherConfig;
import com.aether.effects.clouds.CloudEffect;
import com.aether.effects.lighting.AtmosphereLightingEffect;
import com.aether.effects.lighting.GodRaysEffect;
import com.aether.effects.lighting.SsaoEffect;
import com.aether.effects.particles.WeatherParticleEffect;
import com.aether.effects.post.PostProcessEffect;
import com.aether.effects.shadows.DirectionalShadowEffect;
import com.aether.effects.sky.SkyEffect;
import com.aether.effects.vegetation.VegetationWindEffect;
import com.aether.effects.water.WaterEffect;
import com.aether.integration.EntityRenderIntegration;
import com.aether.integration.OptiFineCompat;
import com.aether.integration.WeatherIntegration;
import com.aether.integration.WorldRenderHooks;
import com.aether.performance.DynamicQualityController;
import com.aether.performance.FrameTimeMonitor;
import com.aether.performance.GpuCapabilityReport;
import com.aether.shader.ShaderCache;
import com.aether.shader.ShaderLoader;
import com.aether.shader.Uniforms;
import com.aether.util.AetherLogger;
import net.minecraft.client.Minecraft;

/**
 * Top-level AETHER Renderer lifecycle & frame orchestrator.
 */
public final class AetherEngine {

    private final AetherConfig config;
    private final RenderCapabilities capabilities = new RenderCapabilities();
    private final RenderResourceManager resourceManager = new RenderResourceManager();
    private final FramebufferManager framebufferManager = new FramebufferManager(capabilities, resourceManager);
    private final RenderStateGuard stateGuard = new RenderStateGuard();
    private final ShaderLoader shaderLoader = new ShaderLoader(resourceManager);
    private final ShaderCache shaderCache = new ShaderCache(shaderLoader);
    private final Uniforms uniforms = new Uniforms();
    private final WorldRenderHooks worldHooks = new WorldRenderHooks();
    private final WeatherIntegration weatherIntegration = new WeatherIntegration();
    private final EntityRenderIntegration entityIntegration = new EntityRenderIntegration();
    private final OptiFineCompat optiFineCompat = new OptiFineCompat();
    private final FrameTimeMonitor frameTimeMonitor = new FrameTimeMonitor();
    private final DynamicQualityController dynamicQuality;
    private final RenderPipeline pipeline = new RenderPipeline();

    private RenderContext context;
    private boolean initialized = false;
    private int lastDisplayW = -1;
    private int lastDisplayH = -1;
    private long lastTickTimeNs = System.nanoTime();

    public AetherEngine(AetherConfig config) {
        this.config = config;
        this.dynamicQuality = new DynamicQualityController(config.profile);
        registerEffects();
    }

    private void registerEffects() {
        // World-space passes (executed in order before off-screen capture)
        pipeline.registerWorldPass(new DirectionalShadowEffect());
        pipeline.registerWorldPass(new SkyEffect());
        pipeline.registerWorldPass(new CloudEffect());
        pipeline.registerWorldPass(new WaterEffect());
        pipeline.registerWorldPass(new VegetationWindEffect());
        pipeline.registerWorldPass(new WeatherParticleEffect());

        // Screen-space / post-processing passes
        pipeline.registerPostPass(new SsaoEffect());
        pipeline.registerPostPass(new AtmosphereLightingEffect());
        pipeline.registerPostPass(new GodRaysEffect());
        pipeline.registerPostPass(new PostProcessEffect());
    }

    public void initializeOnRenderThread() {
        if (initialized) {
            return;
        }
        RenderThreadGuard.bindRenderThread();
        if (!RenderThreadGuard.hasActiveGlContext()) {
            return;
        }

        capabilities.probe();
        Minecraft mc = Minecraft.getMinecraft();
        context = new RenderContext(
                mc,
                config,
                capabilities,
                framebufferManager,
                resourceManager,
                shaderCache,
                uniforms,
                worldHooks,
                weatherIntegration,
                entityIntegration,
                frameTimeMonitor
        );

        lastDisplayW = Math.max(1, mc.displayWidth);
        lastDisplayH = Math.max(1, mc.displayHeight);
        framebufferManager.ensureSize(lastDisplayW, lastDisplayH, config.renderScale,
                config.shadowsEnabled, config.shadowResolution);

        pipeline.init(context);
        initialized = true;
        AetherLogger.info("AETHER Engine initialized (Profile: {}, FBO Ready: {})",
                config.profile.getDisplayName(), framebufferManager.isReady());
    }

    public void onRenderTickStart() {
        frameTimeMonitor.beginFrame();
        long now = System.nanoTime();
        float dtSec = (now - lastTickTimeNs) / 1_000_000_000.0f;
        lastTickTimeNs = now;
        if (dtSec > 0.0f && dtSec < 1.0f) {
            dynamicQuality.update(config, frameTimeMonitor, dtSec);
        }
    }

    public void onRenderWorldLast(float partialTicks) {
        if (!config.enabled) {
            return;
        }
        if (optiFineCompat.isOptiFineShaderActive()) {
            // Yield smoothly to active OptiFine shaderpack to prevent FBO/shadow conflicts
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.theWorld == null) {
            return;
        }

        if (!initialized) {
            initializeOnRenderThread();
            if (!initialized) {
                return;
            }
        }

        frameTimeMonitor.beginAetherPass();
        try {
            int w = Math.max(1, mc.displayWidth);
            int h = Math.max(1, mc.displayHeight);
            if (w != lastDisplayW || h != lastDisplayH) {
                lastDisplayW = w;
                lastDisplayH = h;
                pipeline.resize(w, h);
            }

            framebufferManager.ensureSize(w, h, config.renderScale,
                    config.shadowsEnabled, config.shadowResolution);

            context.partialTicks = partialTicks;
            context.displayWidth = w;
            context.displayHeight = h;

            worldHooks.captureFrameState(mc, partialTicks);

            stateGuard.push(capabilities);
            try {
                pipeline.execute(context);
            } finally {
                stateGuard.pop(capabilities);
            }
        } catch (Throwable t) {
            AetherLogger.error("Error during AETHER render frame; disabling safely to protect vanilla rendering", t);
            config.enabled = false;
        } finally {
            frameTimeMonitor.endAetherPass();
        }
    }

    public void onResourceReload() {
        if (!initialized || !RenderThreadGuard.isRenderThread() || !RenderThreadGuard.hasActiveGlContext()) {
            return;
        }
        AetherLogger.info("Reloading AETHER shaders and render targets...");
        pipeline.dispose(context);
        shaderCache.disposeAll();
        framebufferManager.disposeAll();
        initialized = false;
        initializeOnRenderThread();
    }

    public void onWorldUnload() {
        frameTimeMonitor.reset();
        if (initialized && RenderThreadGuard.isRenderThread() && RenderThreadGuard.hasActiveGlContext()) {
            // Release world-specific shadow target cleanly on dimension/world change
            framebufferManager.disposeAll();
            lastDisplayW = -1;
            lastDisplayH = -1;
        }
    }

    public void shutdown() {
        if (initialized && RenderThreadGuard.isRenderThread() && RenderThreadGuard.hasActiveGlContext()) {
            pipeline.dispose(context);
            shaderCache.disposeAll();
            framebufferManager.disposeAll();
            resourceManager.purgeAll(capabilities.getFboBackend());
        }
        initialized = false;
    }

    public GpuCapabilityReport getCapabilityReport() {
        return capabilities.getReport();
    }

    public FrameTimeMonitor getFrameTimeMonitor() {
        return frameTimeMonitor;
    }

    public DynamicQualityController getDynamicQuality() {
        return dynamicQuality;
    }

    public RenderPipeline getPipeline() {
        return pipeline;
    }

    public WorldRenderHooks getWorldHooks() {
        return worldHooks;
    }

    public OptiFineCompat getOptiFineCompat() {
        return optiFineCompat;
    }

    public int getTrackedResourceCount() {
        return resourceManager.getTrackedResourceCount();
    }
}
