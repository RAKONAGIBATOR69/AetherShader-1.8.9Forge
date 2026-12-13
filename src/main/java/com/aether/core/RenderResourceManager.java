package com.aether.core;

import com.aether.util.AetherLogger;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;

/**
 * Tracks all OpenGL handles allocated by AETHER Renderer so world unloads,
 * resource reloads, and shutdown never leak GPU memory.
 */
public final class RenderResourceManager {

    private final Set<Integer> textures = new HashSet<Integer>();
    private final Set<Integer> fbos = new HashSet<Integer>();
    private final Set<Integer> vbos = new HashSet<Integer>();
    private final Set<Integer> programs = new HashSet<Integer>();

    public void trackTexture(int id) {
        if (id > 0) textures.add(Integer.valueOf(id));
    }

    public void untrackTexture(int id) {
        textures.remove(Integer.valueOf(id));
    }

    public void trackFbo(int id) {
        if (id > 0) fbos.add(Integer.valueOf(id));
    }

    public void untrackFbo(int id) {
        fbos.remove(Integer.valueOf(id));
    }

    public void trackVbo(int id) {
        if (id > 0) vbos.add(Integer.valueOf(id));
    }

    public void untrackVbo(int id) {
        vbos.remove(Integer.valueOf(id));
    }

    public void trackProgram(int id) {
        if (id > 0) programs.add(Integer.valueOf(id));
    }

    public void untrackProgram(int id) {
        programs.remove(Integer.valueOf(id));
    }

    public int getTrackedResourceCount() {
        return textures.size() + fbos.size() + vbos.size() + programs.size();
    }

    /**
     * Sweeps any remaining tracked GL objects on the render thread.
     */
    public void purgeAll(FramebufferBackend fboBackend) {
        if (!RenderThreadGuard.isRenderThread() || !RenderThreadGuard.hasActiveGlContext()) {
            return;
        }
        int leaked = getTrackedResourceCount();
        if (leaked > 0) {
            AetherLogger.info("Purging {} active OpenGL resources (textures={}, fbos={}, vbos={}, programs={})",
                    leaked, textures.size(), fbos.size(), vbos.size(), programs.size());
        }

        Iterator<Integer> itTex = textures.iterator();
        while (itTex.hasNext()) {
            GL11.glDeleteTextures(itTex.next().intValue());
            itTex.remove();
        }
        Iterator<Integer> itFbo = fbos.iterator();
        while (itFbo.hasNext()) {
            if (fboBackend != null) {
                fboBackend.deleteFramebuffer(itFbo.next().intValue());
            }
            itFbo.remove();
        }
        Iterator<Integer> itVbo = vbos.iterator();
        while (itVbo.hasNext()) {
            GL15.glDeleteBuffers(itVbo.next().intValue());
            itVbo.remove();
        }
        Iterator<Integer> itProg = programs.iterator();
        while (itProg.hasNext()) {
            GL20.glDeleteProgram(itProg.next().intValue());
            itProg.remove();
        }
    }
}
