package com.aether.shader;

import com.aether.core.RenderResourceManager;
import com.aether.util.AetherLogger;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

import java.util.HashMap;
import java.util.Map;

/**
 * Encapsulates an OpenGL 2.0 / GLSL 1.20 shader program with cached uniform locations
 * and safe resource disposal.
 */
public final class ShaderProgram {

    private final String name;
    private final int programId;
    private final RenderResourceManager resourceManager;
    private final Map<String, Integer> uniformLocations = new HashMap<String, Integer>();
    private boolean disposed = false;

    public ShaderProgram(String name, int programId, RenderResourceManager resourceManager) {
        this.name = name;
        this.programId = programId;
        this.resourceManager = resourceManager;
        if (programId > 0 && resourceManager != null) {
            resourceManager.trackProgram(programId);
        }
    }

    public void bind() {
        if (!disposed && programId > 0) {
            GL20.glUseProgram(programId);
        }
    }

    public static void unbind() {
        GL20.glUseProgram(0);
    }

    public int getUniformLocation(String uniformName) {
        if (disposed || programId <= 0) {
            return -1;
        }
        Integer cached = uniformLocations.get(uniformName);
        if (cached != null) {
            return cached.intValue();
        }
        int loc = GL20.glGetUniformLocation(programId, uniformName);
        uniformLocations.put(uniformName, Integer.valueOf(loc));
        return loc;
    }

    public boolean isValid() {
        return !disposed && programId > 0;
    }

    public String getName() {
        return name;
    }

    public int getProgramId() {
        return programId;
    }

    public void dispose() {
        if (!disposed && programId > 0) {
            GL20.glDeleteProgram(programId);
            if (resourceManager != null) {
                resourceManager.untrackProgram(programId);
            }
            disposed = true;
            uniformLocations.clear();
        }
    }

    public static ShaderProgram compileAndLink(
            String name,
            String vertSource,
            String fragSource,
            RenderResourceManager resourceManager) {
        int vertId = compileShader(name + ".vsh", GL20.GL_VERTEX_SHADER, vertSource);
        if (vertId == 0) {
            return null;
        }
        int fragId = compileShader(name + ".fsh", GL20.GL_FRAGMENT_SHADER, fragSource);
        if (fragId == 0) {
            GL20.glDeleteShader(vertId);
            return null;
        }

        int progId = GL20.glCreateProgram();
        if (progId == 0) {
            GL20.glDeleteShader(vertId);
            GL20.glDeleteShader(fragId);
            AetherLogger.error("Failed to create GL shader program object for {}", name);
            return null;
        }

        GL20.glAttachShader(progId, vertId);
        GL20.glAttachShader(progId, fragId);
        GL20.glLinkProgram(progId);

        // Shaders can be flagged for deletion immediately after linking
        GL20.glDetachShader(progId, vertId);
        GL20.glDetachShader(progId, fragId);
        GL20.glDeleteShader(vertId);
        GL20.glDeleteShader(fragId);

        int linked = GL20.glGetProgrami(progId, GL20.GL_LINK_STATUS);
        if (linked == GL11.GL_FALSE) {
            String log = GL20.glGetProgramInfoLog(progId, 4096);
            AetherLogger.error("GLSL link error in '{}':\n{}", name, log);
            GL20.glDeleteProgram(progId);
            return null;
        }

        return new ShaderProgram(name, progId, resourceManager);
    }

    private static int compileShader(String label, int shaderType, String source) {
        int shaderId = GL20.glCreateShader(shaderType);
        if (shaderId == 0) {
            AetherLogger.error("Failed to allocate GL shader object for {}", label);
            return 0;
        }
        GL20.glShaderSource(shaderId, source);
        GL20.glCompileShader(shaderId);

        int compiled = GL20.glGetShaderi(shaderId, GL20.GL_COMPILE_STATUS);
        if (compiled == GL11.GL_FALSE) {
            String log = GL20.glGetShaderInfoLog(shaderId, 4096);
            AetherLogger.error("GLSL compile error in '{}':\n{}", label, log);
            GL20.glDeleteShader(shaderId);
            return 0;
        }
        return shaderId;
    }
}
