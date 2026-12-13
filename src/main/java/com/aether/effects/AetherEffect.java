package com.aether.effects;

import com.aether.config.AetherConfig;
import com.aether.core.RenderCapabilities;
import com.aether.core.RenderContext;

/**
 * Modular contract for every AETHER graphical effect.
 * Enforces capability checks, graceful disable reasons, lifecycle cleanup, and CPU timing.
 */
public abstract class AetherEffect {

    private String disableReason = null;
    private float lastCpuTimeMs = 0.0f;
    private boolean initialized = false;

    public abstract String getId();

    public abstract String getDisplayName();

    /**
     * Checks whether hardware capabilities permit this effect.
     * Implementations should call setDisableReason(...) if returning false.
     */
    public abstract boolean isSupported(RenderCapabilities capabilities);

    /**
     * Checks whether user configuration has this effect enabled.
     */
    public abstract boolean isEnabled(AetherConfig config);

    public final void ensureInitialized(RenderContext ctx) {
        if (!initialized) {
            onInit(ctx);
            initialized = true;
        }
    }

    protected abstract void onInit(RenderContext ctx);

    public void onResize(int width, int height) {
    }

    public abstract void render(RenderContext ctx);

    public final void dispose() {
        if (initialized) {
            onDispose();
            initialized = false;
        }
    }

    protected abstract void onDispose();

    protected void setDisableReason(String reason) {
        this.disableReason = reason;
    }

    public String getDisableReason() {
        return disableReason;
    }

    public float getLastCpuTimeMs() {
        return lastCpuTimeMs;
    }

    public void setLastCpuTimeMs(float lastCpuTimeMs) {
        this.lastCpuTimeMs = lastCpuTimeMs;
    }
}
