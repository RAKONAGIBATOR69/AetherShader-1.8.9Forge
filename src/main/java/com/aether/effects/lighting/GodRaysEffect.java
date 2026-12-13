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
 * Screen-space radial sun/moon crepuscular shafts occluded by depth sky mask.
 */
public final class GodRaysEffect extends AetherEffect {

    private ShaderProgram godRaysShader;

    @Override
    public String getId() {
        return "godrays";
    }

    @Override
    public String getDisplayName() {
        return "God & Moon Rays";
    }

    @Override
    public boolean isSupported(RenderCapabilities capabilities) {
        GpuCapabilityReport rep = capabilities.getReport();
        if (rep == null || !rep.canRunPostShaders()) {
            setDisableReason("Requires OpenGL 2.0 + FBO support");
            return false;
        }
        if (!rep.canSampleDepth()) {
            setDisableReason("Requires ARB_depth_texture + FBO blit");
            return false;
        }
        setDisableReason(null);
        return true;
    }

    @Override
    public boolean isEnabled(AetherConfig config) {
        return config.godRaysEnabled || config.moonRaysEnabled;
    }

    @Override
    protected void onInit(RenderContext ctx) {
        godRaysShader = ctx.shaderCache.getOrLoad("god_rays", "shaders/fullscreen.vsh", "shaders/god_rays.fsh");
    }

    @Override
    public void render(RenderContext ctx) {
        if (godRaysShader == null || !godRaysShader.isValid()) {
            return;
        }
        if (ctx.worldHooks.dimensionId != 0 || ctx.worldHooks.underwater || ctx.worldHooks.rainStrength > 0.85f) {
            return;
        }

        boolean useSun = ctx.config.godRaysEnabled && ctx.worldHooks.sunScreenVisible;
        boolean useMoon = !useSun && ctx.config.moonRaysEnabled && ctx.worldHooks.moonScreenVisible;
        if (!useSun && !useMoon) {
            return;
        }

        FramebufferManager.RenderTarget src = ctx.getActiveSource();
        FramebufferManager.RenderTarget dst = ctx.getActiveDest();
        FramebufferManager.RenderTarget scene = ctx.framebuffers.getSceneTarget();
        if (src == null || !src.valid || dst == null || !dst.valid || scene == null || !scene.hasDepth) {
            return;
        }

        ctx.capabilities.getFboBackend().bindFramebuffer(dst.fboId);
        GL11.glViewport(0, 0, dst.width, dst.height);

        GlStateManager.setActiveTexture(GL13.GL_TEXTURE0);
        GlStateManager.bindTexture(src.colorTexId);
        GlStateManager.setActiveTexture(GL13.GL_TEXTURE1);
        GlStateManager.bindTexture(scene.depthTexId);

        godRaysShader.bind();
        ctx.uniforms.setInt(godRaysShader.getUniformLocation("uScene"), 0);
        ctx.uniforms.setInt(godRaysShader.getUniformLocation("uDepth"), 1);
        ctx.uniforms.setInt(godRaysShader.getUniformLocation("uHasDepth"), 1);
        ctx.uniforms.setInt(godRaysShader.getUniformLocation("uSamples"), ctx.config.godRaySamples);
        ctx.uniforms.setVec2(godRaysShader.getUniformLocation("uTexelSize"),
                1.0f / Math.max(1, dst.width), 1.0f / Math.max(1, dst.height));
        ctx.uniforms.setFloat(godRaysShader.getUniformLocation("uAspect"),
                (float) dst.width / (float) Math.max(1, dst.height));
        ctx.uniforms.setInt(godRaysShader.getUniformLocation("uIsSun"), useSun ? 1 : 0);
        ctx.uniforms.setInt(godRaysShader.getUniformLocation("uLensFlareEnabled"), ctx.config.lensFlareEnabled ? 1 : 0);

        float stormFade = 1.0f - ctx.worldHooks.rainStrength * 0.85f;
        ctx.uniforms.setFloat(godRaysShader.getUniformLocation("uLensFlareStrength"),
                (useSun ? 0.62f : 0.22f) * stormFade);

        if (useSun) {
            ctx.uniforms.setVec2(godRaysShader.getUniformLocation("uLightScreenPos"),
                    ctx.worldHooks.sunScreenX, ctx.worldHooks.sunScreenY);
            ctx.uniforms.setVec3(godRaysShader.getUniformLocation("uRayColor"),
                    Math.min(1.0f, ctx.worldHooks.lightColor[0] * 1.04f),
                    ctx.worldHooks.lightColor[1] * 0.88f,
                    ctx.worldHooks.lightColor[2] * 0.72f);
            float strength = (0.58f + 0.36f * ctx.worldHooks.twilightFactor) * stormFade;
            ctx.uniforms.setFloat(godRaysShader.getUniformLocation("uStrength"), strength);
        } else {
            ctx.uniforms.setVec2(godRaysShader.getUniformLocation("uLightScreenPos"),
                    ctx.worldHooks.moonScreenX, ctx.worldHooks.moonScreenY);
            ctx.uniforms.setVec3(godRaysShader.getUniformLocation("uRayColor"), 0.56f, 0.72f, 1.0f);
            ctx.uniforms.setFloat(godRaysShader.getUniformLocation("uStrength"), 0.34f * stormFade);
        }

        ctx.drawFullscreenQuad(godRaysShader);
        ShaderProgram.unbind();
        ctx.swapPostTargets();
    }

    @Override
    protected void onDispose() {
        godRaysShader = null;
    }
}
