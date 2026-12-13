package com.aether.integration;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Reflection-only OptiFine / ShadersMod runtime detector for Minecraft 1.8.9.
 * Avoids any compile-time dependency on OptiFine while letting AETHER Renderer
 * coexist cleanly with OptiFine FPS optimizations and yield when an OptiFine shaderpack is active.
 */
public final class OptiFineCompat {

    private boolean checked = false;
    private boolean optiFinePresent = false;
    private Class<?> shadersClass = null;
    private Method isShaderPackLoadedMethod = null;
    private Field shaderPackLoadedField = null;

    public boolean isOptiFinePresent() {
        ensureProbed();
        return optiFinePresent;
    }

    /**
     * @return true when OptiFine (or ShadersMod) is installed AND an OptiFine shaderpack is currently active.
     */
    public boolean isOptiFineShaderActive() {
        ensureProbed();
        if (!optiFinePresent || shadersClass == null) {
            return false;
        }
        try {
            if (isShaderPackLoadedMethod != null) {
                Object res = isShaderPackLoadedMethod.invoke(null);
                if (res instanceof Boolean) {
                    return ((Boolean) res).booleanValue();
                }
            }
            if (shaderPackLoadedField != null) {
                return shaderPackLoadedField.getBoolean(null);
            }
        } catch (Throwable ignored) {
            // Fall through safely
        }
        return false;
    }

    public String getStatusLabel() {
        ensureProbed();
        if (!optiFinePresent) {
            return "Not Installed";
        }
        return isOptiFineShaderActive() ? "Active Shaderpack (Yielding)" : "Installed (Shaders OFF)";
    }

    private void ensureProbed() {
        if (checked) {
            return;
        }
        checked = true;
        try {
            Class.forName("optifine.OptiFineTweaker");
            optiFinePresent = true;
        } catch (Throwable ignored) {
            try {
                Class.forName("Config");
                optiFinePresent = true;
            } catch (Throwable ignored2) {
                optiFinePresent = false;
            }
        }

        String[] candidates = new String[] {
            "net.optifine.shaders.Shaders",
            "shadersmod.client.Shaders"
        };
        for (int i = 0; i < candidates.length; i++) {
            try {
                Class<?> cls = Class.forName(candidates[i]);
                shadersClass = cls;
                optiFinePresent = true;
                try {
                    isShaderPackLoadedMethod = cls.getDeclaredMethod("isShaderPackLoaded");
                    isShaderPackLoadedMethod.setAccessible(true);
                } catch (Throwable ignored) {
                    isShaderPackLoadedMethod = null;
                }
                try {
                    shaderPackLoadedField = cls.getDeclaredField("shaderPackLoaded");
                    shaderPackLoadedField.setAccessible(true);
                } catch (Throwable ignored) {
                    shaderPackLoadedField = null;
                }
                break;
            } catch (Throwable ignored) {
                // Try next class name
            }
        }
    }
}
