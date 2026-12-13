package com.aether.effects.lighting;

import com.aether.config.AetherConfig;
import com.aether.core.FramebufferManager;
import com.aether.core.RenderCapabilities;
import com.aether.core.RenderContext;
import com.aether.effects.AetherEffect;
import com.aether.performance.GpuCapabilityReport;
import com.aether.shader.ShaderProgram;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;

/**
 * Half-resolution screen-space ambient occlusion pass reading scene depth.
 * Automatically disabled if depth buffer blitting is unsupported on legacy GPUs.
 */
public final class SsaoEffect extends AetherEffect {

    private ShaderProgram ssaoShader;

    @Override
    public String getId() {
        return "ssao";
    }

    @Override
    public String getDisplayName() {
        return "Screen-Space AO";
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
        return config.ssaoEnabled;
    }

    @Override
    protected void onInit(RenderContext ctx) {
        ssaoShader = ctx.shaderCache.getOrLoad("ssao", "shaders/fullscreen.vsh", "shaders/ssao.fsh");
    }

    @Override
    public void render(RenderContext ctx) {
        if (ssaoShader == null || !ssaoShader.isValid()) {
            return;
        }
        FramebufferManager.RenderTarget scene = ctx.framebuffers.getSceneTarget();
        FramebufferManager.RenderTarget halfA = ctx.framebuffers.getHalfResA();
        if (scene == null || !scene.valid || !scene.hasDepth || halfA == null || !halfA.valid) {
            return;
        }

        ctx.capabilities.getFboBackend().bindFramebuffer(halfA.fboId);
        GL11.glViewport(0, 0, halfA.width, halfA.height);

        net.minecraft.client.renderer.GlStateManager.setActiveTexture(GL13.GL_TEXTURE0);
        net.minecraft.client.renderer.GlStateManager.bindTexture(scene.depthTexId);

        ssaoShader.bind();
        ctx.uniforms.setInt(ssaoShader.getUniformLocation("uDepth"), 0);
        ctx.uniforms.setVec2(ssaoShader.getUniformLocation("uTexelSize"),
                1.0f / Math.max(1, scene.width), 1.0f / Math.max(1, scene.height));
        ctx.uniforms.setInt(ssaoShader.getUniformLocation("uSamples"), ctx.config.ssaoSamples);
        ctx.uniforms.setFloat(ssaoShader.getUniformLocation("uTime"), ctx.worldHooks.elapsedSeconds);

        ctx.drawFullscreenQuad(ssaoShader);
        ShaderProgram.unbind();

        ctx.ssaoTextureId = halfA.colorTexId;
        ctx.ssaoActiveThisFrame = true;
    }

    @Override
    protected void onDispose() {
        ssaoShader = null;
    }
}
