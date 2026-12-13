package com.aether.shader;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL20;

import java.nio.FloatBuffer;

/**
 * Zero-allocation uniform upload helpers using reusable direct NIO FloatBuffers.
 */
public final class Uniforms {

    private final FloatBuffer mat4Buffer = BufferUtils.createFloatBuffer(16);

    public void setInt(int location, int v) {
        if (location >= 0) {
            GL20.glUniform1i(location, v);
        }
    }

    public void setFloat(int location, float v) {
        if (location >= 0) {
            GL20.glUniform1f(location, v);
        }
    }

    public void setVec2(int location, float x, float y) {
        if (location >= 0) {
            GL20.glUniform2f(location, x, y);
        }
    }

    public void setVec3(int location, float x, float y, float z) {
        if (location >= 0) {
            GL20.glUniform3f(location, x, y, z);
        }
    }

    public void setVec3(int location, float[] xyz) {
        if (location >= 0 && xyz != null && xyz.length >= 3) {
            GL20.glUniform3f(location, xyz[0], xyz[1], xyz[2]);
        }
    }

    public void setVec4(int location, float x, float y, float z, float w) {
        if (location >= 0) {
            GL20.glUniform4f(location, x, y, z, w);
        }
    }

    public void setMatrix4(int location, float[] colMajor16) {
        if (location >= 0 && colMajor16 != null && colMajor16.length == 16) {
            mat4Buffer.clear();
            mat4Buffer.put(colMajor16);
            mat4Buffer.flip();
            GL20.glUniformMatrix4(location, false, mat4Buffer);
        }
    }
}
