package com.aether.shader;

import com.aether.core.RenderThreadGuard;

import java.util.HashMap;
import java.util.Map;

/**
 * Caches compiled ShaderPrograms and disposes all of them cleanly on resource reload or shutdown.
 */
public final class ShaderCache {

    private final ShaderLoader loader;
    private final Map<String, ShaderProgram> cache = new HashMap<String, ShaderProgram>();

    public ShaderCache(ShaderLoader loader) {
        this.loader = loader;
    }

    public ShaderProgram getOrLoad(String key, String vertPath, String fragPath, String... defines) {
        RenderThreadGuard.assertRenderThread();
        ShaderProgram existing = cache.get(key);
        if (existing != null && existing.isValid()) {
            return existing;
        }
        ShaderProgram loaded = loader.load(key, vertPath, fragPath, defines);
        if (loaded != null) {
            cache.put(key, loaded);
        }
        return loaded;
    }

    public void disposeAll() {
        for (ShaderProgram program : cache.values()) {
            if (program != null) {
                program.dispose();
            }
        }
        cache.clear();
    }
}
