package com.aether.core;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;

import java.nio.IntBuffer;

/**
 * Saves and restores OpenGL & Minecraft GlStateManager state around AETHER render passes.
 * Prevents leaking blend/depth/fog/texture/program/viewport states into Minecraft's GUI or subsequent frames.
 */
public final class RenderStateGuard {

    private final IntBuffer viewportBuffer = BufferUtils.createIntBuffer(16);
    private int savedProgram = 0;
    private int savedFbo = 0;
    private int savedViewportX = 0;
    private int savedViewportY = 0;
    private int savedViewportW = 0;
    private int savedViewportH = 0;
    private boolean pushed = false;

    public void push(RenderCapabilities capabilities) {
        RenderThreadGuard.assertRenderThread();

        if (capabilities.getReport() != null && capabilities.getReport().openGl20) {
            savedProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        } else {
            savedProgram = 0;
        }
        savedFbo = capabilities.getFboBackend().getBoundFramebuffer();

        viewportBuffer.clear();
        GL11.glGetInteger(GL11.GL_VIEWPORT, viewportBuffer);
        savedViewportX = viewportBuffer.get(0);
        savedViewportY = viewportBuffer.get(1);
        savedViewportW = viewportBuffer.get(2);
        savedViewportH = viewportBuffer.get(3);

        // Save fixed-function & matrix stacks
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT
                | GL11.GL_FOG_BIT | GL11.GL_LIGHTING_BIT | GL11.GL_TEXTURE_BIT | GL11.GL_POLYGON_BIT);

        GL11.glMatrixMode(GL11.GL_PROJECTION);
        GL11.glPushMatrix();
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        GL11.glPushMatrix();

        pushed = true;
    }

    public void pop(RenderCapabilities capabilities) {
        if (!pushed) {
            return;
        }
        pushed = false;

        // Restore GLSL shader program
        if (capabilities.getReport() != null && capabilities.getReport().openGl20) {
            GL20.glUseProgram(savedProgram);
        }

        // Unbind secondary texture units cleanly before restoring unit 0
        for (int unit = 3; unit >= 1; unit--) {
            GlStateManager.setActiveTexture(GL13.GL_TEXTURE0 + unit);
            GlStateManager.bindTexture(0);
        }
        GlStateManager.setActiveTexture(GL13.GL_TEXTURE0);

        // Restore matrices
        GL11.glMatrixMode(GL11.GL_PROJECTION);
        GL11.glPopMatrix();
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        GL11.glPopMatrix();

        // Restore GL attrib stack
        GL11.glPopAttrib();

        // Restore FBO and viewport
        if (capabilities.getFboBackend() != FramebufferBackend.NONE) {
            int mcFbo = Minecraft.getMinecraft().getFramebuffer() != null
                    ? Minecraft.getMinecraft().getFramebuffer().framebufferObject
                    : savedFbo;
            capabilities.getFboBackend().bindFramebuffer(mcFbo);
        }
        GL11.glViewport(savedViewportX, savedViewportY, savedViewportW, savedViewportH);

        // Resynchronize Minecraft 1.8.9 GlStateManager caches to clean post-world-render defaults
        GlStateManager.enableTexture2D();
        GlStateManager.enableDepth();
        GlStateManager.depthMask(true);
        GlStateManager.enableAlpha();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        GlStateManager.disableLighting();
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
    }
}
