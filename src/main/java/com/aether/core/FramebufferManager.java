package com.aether.core;

import com.aether.performance.GpuCapabilityReport;
import com.aether.util.AetherLogger;
import org.lwjgl.opengl.ARBTextureFloat;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL14;

import java.nio.ByteBuffer;

/**
 * Manages off-screen Framebuffer Objects (scene color/depth, ping-pong post buffers,
 * half-res SSAO/bloom/cloud buffers, and directional shadow map) with completeness checks
 * and guaranteed leak-free resize/disposal.
 */
public final class FramebufferManager {

    public static final class RenderTarget {
        public final String name;
        public int fboId;
        public int colorTexId;
        public int depthTexId;
        public int width;
        public int height;
        public boolean hasColor;
        public boolean hasDepth;
        public boolean valid;

        RenderTarget(String name) {
            this.name = name;
        }
    }

    private final RenderCapabilities capabilities;
    private final RenderResourceManager resourceManager;

    private RenderTarget sceneTarget;
    private RenderTarget postPing;
    private RenderTarget postPong;
    private RenderTarget halfResA;
    private RenderTarget halfResB;
    private RenderTarget shadowTarget;

    private int currentWidth = -1;
    private int currentHeight = -1;
    private float currentScale = -1.0f;
    private int currentShadowRes = -1;

    public FramebufferManager(RenderCapabilities capabilities, RenderResourceManager resourceManager) {
        this.capabilities = capabilities;
        this.resourceManager = resourceManager;
    }

    public boolean isReady() {
        return sceneTarget != null && sceneTarget.valid && postPing != null && postPing.valid;
    }

    public void ensureSize(int displayWidth, int displayHeight, float renderScale, boolean needShadowMap, int shadowRes) {
        RenderThreadGuard.assertRenderThread();

        GpuCapabilityReport report = capabilities.getReport();
        if (report == null || !report.fboSupported) {
            return;
        }

        int scaledW = Math.max(64, Math.round(displayWidth * renderScale));
        int scaledH = Math.max(64, Math.round(displayHeight * renderScale));

        boolean sizeChanged = (scaledW != currentWidth || scaledH != currentHeight || Math.abs(renderScale - currentScale) > 0.001f);
        if (sizeChanged) {
            disposeScreenTargets();
            currentWidth = scaledW;
            currentHeight = scaledH;
            currentScale = renderScale;

            boolean useFloat = report.floatTextureSupported;
            boolean useDepth = report.canSampleDepth();

            sceneTarget = createTarget("aether_scene", scaledW, scaledH, true, useDepth, useFloat);
            postPing = createTarget("aether_post_ping", scaledW, scaledH, true, false, useFloat);
            postPong = createTarget("aether_post_pong", scaledW, scaledH, true, false, useFloat);

            int halfW = Math.max(32, scaledW / 2);
            int halfH = Math.max(32, scaledH / 2);
            halfResA = createTarget("aether_half_a", halfW, halfH, true, false, false);
            halfResB = createTarget("aether_half_b", halfW, halfH, true, false, false);
        }

        if (needShadowMap && report.depthTextureSupported) {
            if (shadowTarget == null || !shadowTarget.valid || currentShadowRes != shadowRes) {
                disposeTarget(shadowTarget);
                currentShadowRes = shadowRes;
                shadowTarget = createTarget("aether_shadow", shadowRes, shadowRes, false, true, false);
            }
        } else if (!needShadowMap && shadowTarget != null) {
            disposeTarget(shadowTarget);
            shadowTarget = null;
            currentShadowRes = -1;
        }
    }

    private RenderTarget createTarget(String name, int width, int height, boolean withColor, boolean withDepth, boolean tryFloat) {
        FramebufferBackend backend = capabilities.getFboBackend();
        RenderTarget target = new RenderTarget(name);
        target.width = width;
        target.height = height;
        target.hasColor = withColor;
        target.hasDepth = withDepth;

        if (backend == FramebufferBackend.NONE) {
            return target;
        }

        target.fboId = backend.genFramebuffer();
        resourceManager.trackFbo(target.fboId);
        backend.bindFramebuffer(target.fboId);

        if (withColor) {
            target.colorTexId = GL11.glGenTextures();
            resourceManager.trackTexture(target.colorTexId);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, target.colorTexId);

            int internalFormat = tryFloat ? ARBTextureFloat.GL_RGBA16F_ARB : GL11.GL_RGBA8;
            int pixelType = tryFloat ? GL11.GL_FLOAT : GL11.GL_UNSIGNED_BYTE;

            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, internalFormat, width, height, 0,
                    GL11.GL_RGBA, pixelType, (ByteBuffer) null);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
            backend.attachColorTexture2D(target.colorTexId);
        } else {
            // Depth-only shadow FBO: disable color draw/read buffers
            GL11.glDrawBuffer(GL11.GL_NONE);
            GL11.glReadBuffer(GL11.GL_NONE);
        }

        if (withDepth) {
            target.depthTexId = GL11.glGenTextures();
            resourceManager.trackTexture(target.depthTexId);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, target.depthTexId);
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL14.GL_DEPTH_COMPONENT24, width, height, 0,
                    GL11.GL_DEPTH_COMPONENT, GL11.GL_UNSIGNED_INT, (ByteBuffer) null);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
            backend.attachDepthTexture2D(target.depthTexId);
        }

        GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);

        int status = backend.checkStatus();
        if (!backend.isComplete(status)) {
            AetherLogger.warn("FBO '{}' incomplete (status=0x{}), cleaning up and falling back.",
                    name, Integer.toHexString(status));
            backend.bindFramebuffer(0);
            disposeTarget(target);
            target.valid = false;
            return target;
        }

        backend.bindFramebuffer(0);
        target.valid = true;
        return target;
    }

    public void copyFromMinecraftFramebuffer(int mcFboId, int mcWidth, int mcHeight) {
        if (sceneTarget == null || !sceneTarget.valid) {
            return;
        }
        FramebufferBackend backend = capabilities.getFboBackend();
        boolean copyDepth = sceneTarget.hasDepth && capabilities.getReport().framebufferBlitSupported;
        if (capabilities.getReport().framebufferBlitSupported) {
            // Color can scale if renderScale < 1.0; depth must blit cleanly
            backend.blitDepthAndColor(mcFboId, sceneTarget.fboId, mcWidth, mcHeight,
                    sceneTarget.width, sceneTarget.height, true, false);
            if (copyDepth) {
                backend.blitDepthAndColor(mcFboId, sceneTarget.fboId, mcWidth, mcHeight,
                        sceneTarget.width, sceneTarget.height, false, true);
            }
        }
    }

    public RenderTarget getSceneTarget() {
        return sceneTarget;
    }

    public RenderTarget getPostPing() {
        return postPing;
    }

    public RenderTarget getPostPong() {
        return postPong;
    }

    public RenderTarget getHalfResA() {
        return halfResA;
    }

    public RenderTarget getHalfResB() {
        return halfResB;
    }

    public RenderTarget getShadowTarget() {
        return shadowTarget;
    }

    private void disposeTarget(RenderTarget target) {
        if (target == null) return;
        FramebufferBackend backend = capabilities.getFboBackend();
        if (target.fboId > 0) {
            backend.deleteFramebuffer(target.fboId);
            resourceManager.untrackFbo(target.fboId);
            target.fboId = 0;
        }
        if (target.colorTexId > 0) {
            GL11.glDeleteTextures(target.colorTexId);
            resourceManager.untrackTexture(target.colorTexId);
            target.colorTexId = 0;
        }
        if (target.depthTexId > 0) {
            GL11.glDeleteTextures(target.depthTexId);
            resourceManager.untrackTexture(target.depthTexId);
            target.depthTexId = 0;
        }
        target.valid = false;
    }

    private void disposeScreenTargets() {
        disposeTarget(sceneTarget);
        disposeTarget(postPing);
        disposeTarget(postPong);
        disposeTarget(halfResA);
        disposeTarget(halfResB);
        sceneTarget = null;
        postPing = null;
        postPong = null;
        halfResA = null;
        halfResB = null;
    }

    public void disposeAll() {
        disposeScreenTargets();
        disposeTarget(shadowTarget);
        shadowTarget = null;
        currentWidth = -1;
        currentHeight = -1;
        currentScale = -1.0f;
        currentShadowRes = -1;
    }
}
