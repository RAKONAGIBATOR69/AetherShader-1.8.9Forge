package com.aether.core;

import org.lwjgl.opengl.GLContext;

/**
 * Ensures OpenGL resource creation, rendering, and disposal only happen on the active render thread
 * with a current LWJGL2 GL context.
 */
public final class RenderThreadGuard {

    private static volatile Thread renderThread;

    private RenderThreadGuard() {
    }

    public static void bindRenderThread() {
        renderThread = Thread.currentThread();
    }

    public static boolean isRenderThread() {
        Thread current = Thread.currentThread();
        return renderThread == null || renderThread == current;
    }

    public static boolean hasActiveGlContext() {
        try {
            return GLContext.getCapabilities() != null;
        } catch (Throwable t) {
            return false;
        }
    }

    public static void assertRenderThread() {
        if (!isRenderThread()) {
            throw new IllegalStateException("OpenGL call attempted outside Minecraft render thread: "
                    + Thread.currentThread().getName());
        }
        if (!hasActiveGlContext()) {
            throw new IllegalStateException("OpenGL call attempted with no active GL context");
        }
    }
}
