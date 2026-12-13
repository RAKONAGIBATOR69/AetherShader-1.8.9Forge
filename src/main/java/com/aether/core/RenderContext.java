package com.aether.core;

import com.aether.config.AetherConfig;
import com.aether.integration.EntityRenderIntegration;
import com.aether.integration.WeatherIntegration;
import com.aether.integration.WorldRenderHooks;
import com.aether.performance.FrameTimeMonitor;
import com.aether.shader.ShaderCache;
import com.aether.shader.ShaderProgram;
import com.aether.shader.Uniforms;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;

import java.nio.FloatBuffer;

/**
 * Per-frame shared rendering context passed through every AETHER pass.
 * Provides fullscreen quad drawing via VBO (with safe fallback for non-VBO GPUs)
 * and manages ping-pong FBO swaps.
 */
public final class RenderContext {

    public final Minecraft mc;
    public final AetherConfig config;
    public final RenderCapabilities capabilities;
    public final FramebufferManager framebuffers;
    public final RenderResourceManager resourceManager;
    public final ShaderCache shaderCache;
    public final Uniforms uniforms;
    public final WorldRenderHooks worldHooks;
    public final WeatherIntegration weather;
    public final EntityRenderIntegration entityIntegration;
    public final FrameTimeMonitor frameTimeMonitor;

    public float partialTicks;
    public int displayWidth;
    public int displayHeight;

    // Ping-pong post-processing state
    private FramebufferManager.RenderTarget activeSource;
    private FramebufferManager.RenderTarget activeDest;
    public int ssaoTextureId = 0;
    public boolean ssaoActiveThisFrame = false;

    // Shadow state shared with lighting pass
    public int shadowDepthTexId = 0;
    public boolean shadowsActiveThisFrame = false;
    public final float[] lightViewProj = new float[16];

    // Fullscreen quad VBO (2 triangles, XY + UV interleaved)
    private int quadVboId = 0;
    private boolean quadVboReady = false;

    public RenderContext(
            Minecraft mc,
            AetherConfig config,
            RenderCapabilities capabilities,
            FramebufferManager framebuffers,
            RenderResourceManager resourceManager,
            ShaderCache shaderCache,
            Uniforms uniforms,
            WorldRenderHooks worldHooks,
            WeatherIntegration weather,
            EntityRenderIntegration entityIntegration,
            FrameTimeMonitor frameTimeMonitor) {
        this.mc = mc;
        this.config = config;
        this.capabilities = capabilities;
        this.framebuffers = framebuffers;
        this.resourceManager = resourceManager;
        this.shaderCache = shaderCache;
        this.uniforms = uniforms;
        this.worldHooks = worldHooks;
        this.weather = weather;
        this.entityIntegration = entityIntegration;
        this.frameTimeMonitor = frameTimeMonitor;
    }

    public void initQuadGeometry() {
        if (quadVboReady || capabilities.getReport() == null || !capabilities.getReport().vboSupported) {
            return;
        }
        // NDC quad [-1..1] with UV [0..1]
        float[] verts = new float[] {
            -1f, -1f, 0f, 0f,
             1f, -1f, 1f, 0f,
             1f,  1f, 1f, 1f,
            -1f, -1f, 0f, 0f,
             1f,  1f, 1f, 1f,
            -1f,  1f, 0f, 1f
        };
        FloatBuffer buf = BufferUtils.createFloatBuffer(verts.length);
        buf.put(verts);
        buf.flip();

        quadVboId = GL15.glGenBuffers();
        resourceManager.trackVbo(quadVboId);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, quadVboId);
        GL15.glBufferData(GL15.GL_ARRAY_BUFFER, buf, GL15.GL_STATIC_DRAW);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
        quadVboReady = (quadVboId > 0);
    }

    public void disposeQuadGeometry() {
        if (quadVboId > 0) {
            GL15.glDeleteBuffers(quadVboId);
            resourceManager.untrackVbo(quadVboId);
            quadVboId = 0;
        }
        quadVboReady = false;
    }

    public void resetPostChain() {
        activeSource = framebuffers.getSceneTarget();
        activeDest = framebuffers.getPostPing();
        ssaoTextureId = 0;
        ssaoActiveThisFrame = false;
        shadowDepthTexId = 0;
        shadowsActiveThisFrame = false;
    }

    public FramebufferManager.RenderTarget getActiveSource() {
        return activeSource;
    }

    public FramebufferManager.RenderTarget getActiveDest() {
        return activeDest;
    }

    public void swapPostTargets() {
        if (activeDest == framebuffers.getPostPing()) {
            activeSource = framebuffers.getPostPing();
            activeDest = framebuffers.getPostPong();
        } else {
            activeSource = framebuffers.getPostPong();
            activeDest = framebuffers.getPostPing();
        }
    }

    /**
     * Draws a fullscreen quad covering NDC [-1, 1] using VBO when supported,
     * falling back to immediate/Tessellator quad on non-VBO contexts.
     */
    public void drawFullscreenQuad(ShaderProgram program) {
        if (quadVboReady) {
            // Legacy GLSL 1.20 fixed-function vertex attributes (gl_Vertex, gl_MultiTexCoord0)
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, quadVboId);
            GL11.glEnableClientState(GL11.GL_VERTEX_ARRAY);
            GL11.glEnableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
            GL11.glVertexPointer(2, GL11.GL_FLOAT, 16, 0L);
            GL11.glTexCoordPointer(2, GL11.GL_FLOAT, 16, 8L);
            GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 6);
            GL11.glDisableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
            GL11.glDisableClientState(GL11.GL_VERTEX_ARRAY);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
        } else {
            Tessellator tess = Tessellator.getInstance();
            WorldRenderer wr = tess.getWorldRenderer();
            wr.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
            wr.pos(-1.0, -1.0, 0.0).tex(0.0, 0.0).endVertex();
            wr.pos( 1.0, -1.0, 0.0).tex(1.0, 0.0).endVertex();
            wr.pos( 1.0,  1.0, 0.0).tex(1.0, 1.0).endVertex();
            wr.pos(-1.0,  1.0, 0.0).tex(0.0, 1.0).endVertex();
            tess.draw();
        }
    }
}
