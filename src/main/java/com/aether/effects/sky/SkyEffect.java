package com.aether.effects.sky;

import com.aether.config.AetherConfig;
import com.aether.core.RenderCapabilities;
import com.aether.core.RenderContext;
import com.aether.effects.AetherEffect;
import com.aether.shader.ShaderProgram;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.opengl.GL11;

/**
 * Procedural atmospheric sky dome with time-of-day Rayleigh/Mie gradient,
 * sun/moon halos, and twinkling stars.
 */
public final class SkyEffect extends AetherEffect {

    private ShaderProgram skyShader;

    @Override
    public String getId() {
        return "sky";
    }

    @Override
    public String getDisplayName() {
        return "Procedural Sky";
    }

    @Override
    public boolean isSupported(RenderCapabilities capabilities) {
        if (capabilities.getReport() == null || !capabilities.getReport().openGl20) {
            setDisableReason("Requires OpenGL 2.0 / GLSL 1.20");
            return false;
        }
        setDisableReason(null);
        return true;
    }

    @Override
    public boolean isEnabled(AetherConfig config) {
        return config.skyEnabled;
    }

    @Override
    protected void onInit(RenderContext ctx) {
        skyShader = ctx.shaderCache.getOrLoad("sky", "shaders/sky.vsh", "shaders/sky.fsh");
    }

    @Override
    public void render(RenderContext ctx) {
        if (skyShader == null || !skyShader.isValid()) {
            return;
        }
        // Only Overworld receives procedural sky dome; Nether/End retain vanilla sky
        if (ctx.worldHooks.dimensionId != 0 || ctx.worldHooks.underwater) {
            return;
        }

        GlStateManager.enableDepth();
        GlStateManager.depthFunc(GL11.GL_LEQUAL);
        GlStateManager.depthMask(false);
        GlStateManager.disableCull();
        GlStateManager.disableBlend();
        GL11.glDepthRange(1.0, 1.0);

        skyShader.bind();
        ctx.uniforms.setVec3(skyShader.getUniformLocation("uSunDir"), ctx.worldHooks.sunDirection);
        ctx.uniforms.setVec3(skyShader.getUniformLocation("uMoonDir"), ctx.worldHooks.moonDirection);
        ctx.uniforms.setVec3(skyShader.getUniformLocation("uFogColor"), ctx.worldHooks.fogColor);
        ctx.uniforms.setFloat(skyShader.getUniformLocation("uDayFactor"), ctx.worldHooks.dayFactor);
        ctx.uniforms.setFloat(skyShader.getUniformLocation("uTwilightFactor"), ctx.worldHooks.twilightFactor);
        ctx.uniforms.setFloat(skyShader.getUniformLocation("uRainStrength"), ctx.worldHooks.rainStrength);
        ctx.uniforms.setFloat(skyShader.getUniformLocation("uTime"), ctx.worldHooks.elapsedSeconds);

        // Draw enclosed sky box projected at depth=1.0 via glDepthRange(1.0, 1.0): never clips hills/chunks
        float r = 48.0f;
        Tessellator tess = Tessellator.getInstance();
        WorldRenderer wr = tess.getWorldRenderer();
        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION);
        // Top
        wr.pos(-r,  r, -r).endVertex();
        wr.pos( r,  r, -r).endVertex();
        wr.pos( r,  r,  r).endVertex();
        wr.pos(-r,  r,  r).endVertex();
        // Bottom (closes lower hemisphere so looking down over horizon void never leaks artifacts)
        wr.pos(-r, -r, -r).endVertex();
        wr.pos(-r, -r,  r).endVertex();
        wr.pos( r, -r,  r).endVertex();
        wr.pos( r, -r, -r).endVertex();
        // North
        wr.pos(-r, -r, -r).endVertex();
        wr.pos( r, -r, -r).endVertex();
        wr.pos( r,  r, -r).endVertex();
        wr.pos(-r,  r, -r).endVertex();
        // South
        wr.pos(-r, -r, r).endVertex();
        wr.pos(-r,  r, r).endVertex();
        wr.pos( r,  r, r).endVertex();
        wr.pos( r, -r, r).endVertex();
        // West
        wr.pos(-r, -r, -r).endVertex();
        wr.pos(-r,  r, -r).endVertex();
        wr.pos(-r,  r,  r).endVertex();
        wr.pos(-r, -r,  r).endVertex();
        // East
        wr.pos(r, -r, -r).endVertex();
        wr.pos(r, -r,  r).endVertex();
        wr.pos(r,  r,  r).endVertex();
        wr.pos(r,  r, -r).endVertex();
        tess.draw();

        ShaderProgram.unbind();
        GL11.glDepthRange(0.0, 1.0);
        GlStateManager.depthMask(true);
    }

    @Override
    protected void onDispose() {
        skyShader = null;
    }
}
