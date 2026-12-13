package com.aether.core;

import com.aether.effects.AetherEffect;
import com.aether.shader.ShaderProgram;
import com.aether.util.AetherLogger;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.shader.Framebuffer;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Executes ordered world-space and screen-space post-processing passes with strict GL state isolation.
 */
public final class RenderPipeline {

    private final List<AetherEffect> worldPasses = new ArrayList<AetherEffect>();
    private final List<AetherEffect> postPasses = new ArrayList<AetherEffect>();
    private final List<AetherEffect> allEffects = new ArrayList<AetherEffect>();

    private ShaderProgram blitCopyProgram;

    public void registerWorldPass(AetherEffect effect) {
        worldPasses.add(effect);
        allEffects.add(effect);
    }

    public void registerPostPass(AetherEffect effect) {
        postPasses.add(effect);
        allEffects.add(effect);
    }

    public List<AetherEffect> getAllEffects() {
        return Collections.unmodifiableList(allEffects);
    }

    public void init(RenderContext ctx) {
        ctx.initQuadGeometry();
        if (ctx.capabilities.getReport().openGl20) {
            blitCopyProgram = ctx.shaderCache.getOrLoad("blit_copy", "shaders/fullscreen.vsh", "shaders/blit_copy.fsh");
        }
        for (int i = 0; i < allEffects.size(); i++) {
            AetherEffect eff = allEffects.get(i);
            if (eff.isSupported(ctx.capabilities)) {
                eff.ensureInitialized(ctx);
            } else {
                AetherLogger.info("Effect '{}' disabled: {}", eff.getDisplayName(), eff.getDisableReason());
            }
        }
    }

    public void resize(int width, int height) {
        for (int i = 0; i < allEffects.size(); i++) {
            allEffects.get(i).onResize(width, height);
        }
    }

    public void execute(RenderContext ctx) {
        ctx.resetPostChain();

        // 1. World-space passes (shadows, sky, clouds, water, vegetation wind, particles)
        for (int i = 0; i < worldPasses.size(); i++) {
            AetherEffect effect = worldPasses.get(i);
            runEffectTimed(effect, ctx);
        }

        // 2. Post-processing & screen-space lighting passes
        if (!ctx.capabilities.getReport().canRunPostShaders() || !ctx.framebuffers.isReady()) {
            return;
        }

        Framebuffer mcFbo = ctx.mc.getFramebuffer();
        if (mcFbo == null) {
            return;
        }

        ctx.framebuffers.copyFromMinecraftFramebuffer(
                mcFbo.framebufferObject,
                ctx.displayWidth,
                ctx.displayHeight
        );

        // Setup orthographic fullscreen state for screen-space passes
        GL11.glMatrixMode(GL11.GL_PROJECTION);
        GL11.glLoadIdentity();
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        GL11.glLoadIdentity();
        GlStateManager.disableDepth();
        GlStateManager.depthMask(false);
        GlStateManager.disableBlend();
        GlStateManager.disableAlpha();
        GlStateManager.disableLighting();
        GlStateManager.disableCull();

        for (int i = 0; i < postPasses.size(); i++) {
            AetherEffect effect = postPasses.get(i);
            runEffectTimed(effect, ctx);
        }

        // 3. Composite final activeSource back to Minecraft's main framebuffer
        FramebufferManager.RenderTarget finalTarget = ctx.getActiveSource();
        if (finalTarget != null && finalTarget.valid && blitCopyProgram != null && blitCopyProgram.isValid()) {
            ctx.capabilities.getFboBackend().bindFramebuffer(mcFbo.framebufferObject);
            GL11.glViewport(0, 0, ctx.displayWidth, ctx.displayHeight);
            GlStateManager.setActiveTexture(GL13.GL_TEXTURE0);
            GlStateManager.bindTexture(finalTarget.colorTexId);

            blitCopyProgram.bind();
            ctx.uniforms.setInt(blitCopyProgram.getUniformLocation("uScene"), 0);
            ctx.drawFullscreenQuad(blitCopyProgram);
            ShaderProgram.unbind();
        }
    }

    private void runEffectTimed(AetherEffect effect, RenderContext ctx) {
        if (!effect.isEnabled(ctx.config) || !effect.isSupported(ctx.capabilities)) {
            effect.setLastCpuTimeMs(0.0f);
            return;
        }
        effect.ensureInitialized(ctx);
        long t0 = System.nanoTime();
        effect.render(ctx);
        float ms = (System.nanoTime() - t0) / 1_000_000.0f;
        effect.setLastCpuTimeMs(ms);
        ctx.frameTimeMonitor.recordPassTime(effect.getDisplayName(), ms);
    }

    public void dispose(RenderContext ctx) {
        for (int i = 0; i < allEffects.size(); i++) {
            allEffects.get(i).dispose();
        }
        blitCopyProgram = null;
        ctx.disposeQuadGeometry();
    }
}
