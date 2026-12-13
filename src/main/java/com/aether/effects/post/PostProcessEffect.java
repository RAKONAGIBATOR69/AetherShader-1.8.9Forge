package com.aether.effects.post;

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
 * Final post-processing pass: optional half-res separable bloom, lightweight filmic tone mapping,
 * saturation/contrast/gamma grading, and optional subtle vignette.
 */
public final class PostProcessEffect extends AetherEffect {

    private ShaderProgram bloomExtractShader;
    private ShaderProgram bloomBlurShader;
    private ShaderProgram postShader;

    @Override
    public String getId() {
        return "postprocess";
    }

    @Override
    public String getDisplayName() {
        return "Tone Map & Post-Process";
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
        return config.postProcessEnabled;
    }

    @Override
    protected void onInit(RenderContext ctx) {
        bloomExtractShader = ctx.shaderCache.getOrLoad("bloom_extract", "shaders/fullscreen.vsh", "shaders/bloom_extract.fsh");
        bloomBlurShader = ctx.shaderCache.getOrLoad("bloom_blur", "shaders/fullscreen.vsh", "shaders/bloom_blur.fsh");
        postShader = ctx.shaderCache.getOrLoad("post_process", "shaders/fullscreen.vsh", "shaders/post_process.fsh");
    }

    @Override
    public void render(RenderContext ctx) {
        if (postShader == null || !postShader.isValid()) {
            return;
        }

        FramebufferManager.RenderTarget src = ctx.getActiveSource();
        FramebufferManager.RenderTarget dst = ctx.getActiveDest();
        if (src == null || !src.valid || dst == null || !dst.valid) {
            return;
        }

        boolean doBloom = ctx.config.bloomEnabled
                && bloomExtractShader != null && bloomExtractShader.isValid()
                && bloomBlurShader != null && bloomBlurShader.isValid()
                && ctx.framebuffers.getHalfResA() != null && ctx.framebuffers.getHalfResA().valid
                && ctx.framebuffers.getHalfResB() != null && ctx.framebuffers.getHalfResB().valid;

        int bloomTexId = 0;
        if (doBloom) {
            FramebufferManager.RenderTarget halfA = ctx.framebuffers.getHalfResA();
            FramebufferManager.RenderTarget halfB = ctx.framebuffers.getHalfResB();

            // 1. Bright extract into halfA
            ctx.capabilities.getFboBackend().bindFramebuffer(halfA.fboId);
            GL11.glViewport(0, 0, halfA.width, halfA.height);
            GlStateManager.setActiveTexture(GL13.GL_TEXTURE0);
            GlStateManager.bindTexture(src.colorTexId);
            bloomExtractShader.bind();
            ctx.uniforms.setInt(bloomExtractShader.getUniformLocation("uScene"), 0);
            ctx.uniforms.setFloat(bloomExtractShader.getUniformLocation("uThreshold"), 0.72f);
            ctx.drawFullscreenQuad(bloomExtractShader);

            // 2. Horizontal blur halfA -> halfB
            ctx.capabilities.getFboBackend().bindFramebuffer(halfB.fboId);
            GlStateManager.bindTexture(halfA.colorTexId);
            bloomBlurShader.bind();
            ctx.uniforms.setInt(bloomBlurShader.getUniformLocation("uSource"), 0);
            ctx.uniforms.setVec2(bloomBlurShader.getUniformLocation("uDirection"), 1.6f / halfA.width, 0.0f);
            ctx.drawFullscreenQuad(bloomBlurShader);

            // 3. Vertical blur halfB -> halfA
            ctx.capabilities.getFboBackend().bindFramebuffer(halfA.fboId);
            GlStateManager.bindTexture(halfB.colorTexId);
            ctx.uniforms.setVec2(bloomBlurShader.getUniformLocation("uDirection"), 0.0f, 1.6f / halfA.height);
            ctx.drawFullscreenQuad(bloomBlurShader);

            ShaderProgram.unbind();
            bloomTexId = halfA.colorTexId;
        }

        // 4. Final composite & tone mapping
        ctx.capabilities.getFboBackend().bindFramebuffer(dst.fboId);
        GL11.glViewport(0, 0, dst.width, dst.height);

        GlStateManager.setActiveTexture(GL13.GL_TEXTURE0);
        GlStateManager.bindTexture(src.colorTexId);
        if (doBloom && bloomTexId > 0) {
            GlStateManager.setActiveTexture(GL13.GL_TEXTURE1);
            GlStateManager.bindTexture(bloomTexId);
        }

        postShader.bind();
        ctx.uniforms.setInt(postShader.getUniformLocation("uScene"), 0);
        ctx.uniforms.setInt(postShader.getUniformLocation("uBloom"), 1);
        ctx.uniforms.setInt(postShader.getUniformLocation("uBloomEnabled"), doBloom ? 1 : 0);
        ctx.uniforms.setFloat(postShader.getUniformLocation("uBloomIntensity"), ctx.config.bloomIntensity);
        ctx.uniforms.setInt(postShader.getUniformLocation("uVignetteEnabled"), ctx.config.vignetteEnabled ? 1 : 0);
        ctx.uniforms.setFloat(postShader.getUniformLocation("uVignetteIntensity"), ctx.config.vignetteIntensity);
        ctx.uniforms.setFloat(postShader.getUniformLocation("uGamma"), ctx.config.gamma);
        ctx.uniforms.setFloat(postShader.getUniformLocation("uSaturation"), ctx.config.saturation);
        ctx.uniforms.setFloat(postShader.getUniformLocation("uContrast"), ctx.config.contrast);

        ctx.drawFullscreenQuad(postShader);
        ShaderProgram.unbind();
        ctx.swapPostTargets();
    }

    @Override
    protected void onDispose() {
        bloomExtractShader = null;
        bloomBlurShader = null;
        postShader = null;
    }
}
