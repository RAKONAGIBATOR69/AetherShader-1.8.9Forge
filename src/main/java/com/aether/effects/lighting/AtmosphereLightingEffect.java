package com.aether.effects.lighting;

import com.aether.config.AetherConfig;
import com.aether.core.FramebufferManager;
import com.aether.core.RenderCapabilities;
import com.aether.core.RenderContext;
import com.aether.effects.AetherEffect;
import com.aether.performance.GpuCapabilityReport;
import com.aether.shader.ShaderProgram;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;

/**
 * Combines time-of-day atmospheric color grading, wrap directional lighting,
 * PCF shadow projection, SSAO modulation, and height/distance fog.
 */
public final class AtmosphereLightingEffect extends AetherEffect {

    private ShaderProgram lightingShader;

    @Override
    public String getId() {
        return "lighting";
    }

    @Override
    public String getDisplayName() {
        return "Atmosphere & Lighting";
    }

    @Override
    public boolean isSupported(RenderCapabilities capabilities) {
        GpuCapabilityReport rep = capabilities.getReport();
        if (rep == null || !rep.canRunPostShaders()) {
            setDisableReason("Requires OpenGL 2.0 + FBO support");
            return false;
        }
        setDisableReason(null);
        return true;
    }

    @Override
    public boolean isEnabled(AetherConfig config) {
        return config.lightingEnabled || config.fogEnabled || config.ssaoEnabled || config.shadowsEnabled;
    }

    @Override
    protected void onInit(RenderContext ctx) {
        lightingShader = ctx.shaderCache.getOrLoad("atmosphere_lighting",
                "shaders/fullscreen.vsh", "shaders/atmosphere_lighting.fsh");
    }

    @Override
    public void render(RenderContext ctx) {
        if (lightingShader == null || !lightingShader.isValid()) {
            return;
        }

        FramebufferManager.RenderTarget src = ctx.getActiveSource();
        FramebufferManager.RenderTarget dst = ctx.getActiveDest();
        FramebufferManager.RenderTarget scene = ctx.framebuffers.getSceneTarget();
        if (src == null || !src.valid || dst == null || !dst.valid || scene == null) {
            return;
        }

        ctx.capabilities.getFboBackend().bindFramebuffer(dst.fboId);
        GL11.glViewport(0, 0, dst.width, dst.height);

        GlStateManager.setActiveTexture(GL13.GL_TEXTURE0);
        GlStateManager.bindTexture(src.colorTexId);

        boolean hasDepth = scene.hasDepth && scene.depthTexId > 0;
        if (hasDepth) {
            GlStateManager.setActiveTexture(GL13.GL_TEXTURE1);
            GlStateManager.bindTexture(scene.depthTexId);
        }

        boolean hasSsao = ctx.ssaoActiveThisFrame && ctx.ssaoTextureId > 0;
        if (hasSsao) {
            GlStateManager.setActiveTexture(GL13.GL_TEXTURE2);
            GlStateManager.bindTexture(ctx.ssaoTextureId);
        }

        boolean hasShadows = ctx.shadowsActiveThisFrame && ctx.shadowDepthTexId > 0;
        if (hasShadows) {
            GlStateManager.setActiveTexture(GL13.GL_TEXTURE3);
            GlStateManager.bindTexture(ctx.shadowDepthTexId);
        }

        lightingShader.bind();
        ctx.uniforms.setInt(lightingShader.getUniformLocation("uScene"), 0);
        ctx.uniforms.setInt(lightingShader.getUniformLocation("uDepth"), 1);
        ctx.uniforms.setInt(lightingShader.getUniformLocation("uSsao"), 2);
        ctx.uniforms.setInt(lightingShader.getUniformLocation("uShadowMap"), 3);

        ctx.uniforms.setMatrix4(lightingShader.getUniformLocation("uInvViewProj"), ctx.worldHooks.invViewProj);
        ctx.uniforms.setMatrix4(lightingShader.getUniformLocation("uLightViewProj"), ctx.lightViewProj);
        ctx.uniforms.setVec2(lightingShader.getUniformLocation("uTexelSize"),
                1.0f / Math.max(1, dst.width), 1.0f / Math.max(1, dst.height));
        ctx.uniforms.setVec3(lightingShader.getUniformLocation("uCameraPos"),
                (float) ctx.worldHooks.cameraX, (float) ctx.worldHooks.cameraY, (float) ctx.worldHooks.cameraZ);
        ctx.uniforms.setVec3(lightingShader.getUniformLocation("uSunDir"), ctx.worldHooks.sunDirection);
        ctx.uniforms.setVec3(lightingShader.getUniformLocation("uLightColor"), ctx.worldHooks.lightColor);
        ctx.uniforms.setVec3(lightingShader.getUniformLocation("uFogColor"), ctx.worldHooks.fogColor);

        ctx.uniforms.setInt(lightingShader.getUniformLocation("uHasDepth"), hasDepth ? 1 : 0);
        ctx.uniforms.setInt(lightingShader.getUniformLocation("uHasSsao"), hasSsao ? 1 : 0);
        ctx.uniforms.setInt(lightingShader.getUniformLocation("uHasShadows"), hasShadows ? 1 : 0);
        ctx.uniforms.setInt(lightingShader.getUniformLocation("uPcfTaps"), ctx.config.shadowPcfTaps);
        ctx.uniforms.setFloat(lightingShader.getUniformLocation("uShadowRes"), (float) ctx.config.shadowResolution);
        ctx.uniforms.setFloat(lightingShader.getUniformLocation("uShadowDist"), ctx.config.shadowDistance);

        ctx.uniforms.setInt(lightingShader.getUniformLocation("uLightingEnabled"), ctx.config.lightingEnabled ? 1 : 0);
        ctx.uniforms.setFloat(lightingShader.getUniformLocation("uAmbientStrength"), ctx.config.ambientStrength);
        ctx.uniforms.setFloat(lightingShader.getUniformLocation("uSunStrength"), ctx.config.sunLightStrength);
        ctx.uniforms.setFloat(lightingShader.getUniformLocation("uDayFactor"), ctx.worldHooks.dayFactor);
        ctx.uniforms.setFloat(lightingShader.getUniformLocation("uTwilightFactor"), ctx.worldHooks.twilightFactor);
        ctx.uniforms.setFloat(lightingShader.getUniformLocation("uRainStrength"), ctx.worldHooks.rainStrength);

        boolean allowFog = ctx.config.fogEnabled && ctx.worldHooks.dimensionId == 0 && !ctx.worldHooks.hasBlindness;
        ctx.uniforms.setInt(lightingShader.getUniformLocation("uFogEnabled"), allowFog ? 1 : 0);
        ctx.uniforms.setFloat(lightingShader.getUniformLocation("uFogDensity"), ctx.config.fogDensity);
        ctx.uniforms.setFloat(lightingShader.getUniformLocation("uHeightFogStrength"), ctx.config.heightFogStrength);
        ctx.uniforms.setInt(lightingShader.getUniformLocation("uUnderwater"),
                (ctx.worldHooks.underwater || ctx.worldHooks.inLava) ? 1 : 0);

        ctx.drawFullscreenQuad(lightingShader);
        ShaderProgram.unbind();
        ctx.swapPostTargets();
    }

    @Override
    protected void onDispose() {
        lightingShader = null;
    }
}
