package com.aether.effects.clouds;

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
 * Dual-mode procedural clouds: fast analytical FBM layer for weak GPUs,
 * optional multi-slice parallax volumetric cloud layer for High profile.
 */
public final class CloudEffect extends AetherEffect {

    private ShaderProgram cloudShader;

    @Override
    public String getId() {
        return "clouds";
    }

    @Override
    public String getDisplayName() {
        return "Procedural Clouds";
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
        return config.cloudsEnabled;
    }

    @Override
    protected void onInit(RenderContext ctx) {
        cloudShader = ctx.shaderCache.getOrLoad("clouds", "shaders/clouds.vsh", "shaders/clouds.fsh");
    }

    @Override
    public void render(RenderContext ctx) {
        if (cloudShader == null || !cloudShader.isValid()) {
            return;
        }
        if (ctx.worldHooks.dimensionId != 0 || ctx.worldHooks.underwater) {
            return;
        }

        GlStateManager.enableDepth();
        GlStateManager.depthFunc(GL11.GL_LEQUAL);
        GlStateManager.depthMask(false);
        GlStateManager.disableCull();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);

        float farClip = Math.max(96.0f, ctx.mc.gameSettings.renderDistanceChunks * 16.0f * 1.15f);
        float span = Math.min(220.0f, farClip);

        cloudShader.bind();
        ctx.uniforms.setVec3(cloudShader.getUniformLocation("uCameraPos"),
                (float) ctx.worldHooks.cameraX, (float) ctx.worldHooks.cameraY, (float) ctx.worldHooks.cameraZ);
        ctx.uniforms.setVec3(cloudShader.getUniformLocation("uSunDir"), ctx.worldHooks.sunDirection);
        ctx.uniforms.setVec3(cloudShader.getUniformLocation("uFogColor"), ctx.worldHooks.fogColor);
        ctx.uniforms.setFloat(cloudShader.getUniformLocation("uTime"), ctx.worldHooks.elapsedSeconds);
        ctx.uniforms.setFloat(cloudShader.getUniformLocation("uCloudSpeed"), ctx.config.cloudSpeed);
        ctx.uniforms.setFloat(cloudShader.getUniformLocation("uDayFactor"), ctx.worldHooks.dayFactor);
        ctx.uniforms.setFloat(cloudShader.getUniformLocation("uTwilightFactor"), ctx.worldHooks.twilightFactor);
        ctx.uniforms.setFloat(cloudShader.getUniformLocation("uRainStrength"), ctx.worldHooks.rainStrength);
        ctx.uniforms.setFloat(cloudShader.getUniformLocation("uMaxDist"), span * 0.92f);
        ctx.uniforms.setInt(cloudShader.getUniformLocation("uVolumetric"), ctx.config.volumetricCloudsEnabled ? 1 : 0);
        ctx.uniforms.setInt(cloudShader.getUniformLocation("uSteps"), ctx.config.cloudSteps);

        // World-height cloud layer at Y = 152 (stays cleanly above typical terrain without clipping far plane)
        float planeY = (float) (152.0 - ctx.worldHooks.cameraY);

        Tessellator tess = Tessellator.getInstance();
        WorldRenderer wr = tess.getWorldRenderer();
        wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION);
        wr.pos(-span, planeY, -span).endVertex();
        wr.pos( span, planeY, -span).endVertex();
        wr.pos( span, planeY,  span).endVertex();
        wr.pos(-span, planeY,  span).endVertex();
        tess.draw();

        ShaderProgram.unbind();
        GlStateManager.depthMask(true);
    }

    @Override
    protected void onDispose() {
        cloudShader = null;
    }
}
