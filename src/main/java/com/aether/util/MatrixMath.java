package com.aether.util;

/**
 * Zero-allocation 4x4 column-major OpenGL matrix math utilities.
 * All operations write into caller-supplied float[16] arrays to avoid per-frame GC pressure.
 */
public final class MatrixMath {

    private MatrixMath() {
    }

    public static void setIdentity(float[] m) {
        for (int i = 0; i < 16; i++) {
            m[i] = 0.0f;
        }
        m[0] = 1.0f;
        m[5] = 1.0f;
        m[10] = 1.0f;
        m[15] = 1.0f;
    }

    /**
     * Multiplies two column-major 4x4 matrices: out = a * b.
     * Safe when out aliases a or b? No: caller should pass a distinct out array.
     */
    public static void multiply(float[] a, float[] b, float[] out) {
        for (int col = 0; col < 4; col++) {
            int c4 = col * 4;
            float b0 = b[c4];
            float b1 = b[c4 + 1];
            float b2 = b[c4 + 2];
            float b3 = b[c4 + 3];
            out[c4]     = a[0] * b0 + a[4] * b1 + a[8]  * b2 + a[12] * b3;
            out[c4 + 1] = a[1] * b0 + a[5] * b1 + a[9]  * b2 + a[13] * b3;
            out[c4 + 2] = a[2] * b0 + a[6] * b1 + a[10] * b2 + a[14] * b3;
            out[c4 + 3] = a[3] * b0 + a[7] * b1 + a[11] * b2 + a[15] * b3;
        }
    }

    /**
     * Computes inverse of a 4x4 column-major matrix using Laplace expansion.
     *
     * @return true if invertible (determinant != 0), false if singular (identity written to out).
     */
    public static boolean invert(float[] m, float[] out) {
        float m00 = m[0],  m01 = m[1],  m02 = m[2],  m03 = m[3];
        float m10 = m[4],  m11 = m[5],  m12 = m[6],  m13 = m[7];
        float m20 = m[8],  m21 = m[9],  m22 = m[10], m23 = m[11];
        float m30 = m[12], m31 = m[13], m32 = m[14], m33 = m[15];

        float b00 = m00 * m11 - m01 * m10;
        float b01 = m00 * m12 - m02 * m10;
        float b02 = m00 * m13 - m03 * m10;
        float b03 = m01 * m12 - m02 * m11;
        float b04 = m01 * m13 - m03 * m11;
        float b05 = m02 * m13 - m03 * m12;
        float b06 = m20 * m31 - m21 * m30;
        float b07 = m20 * m32 - m22 * m30;
        float b08 = m20 * m33 - m23 * m30;
        float b09 = m21 * m32 - m22 * m31;
        float b10 = m21 * m33 - m23 * m31;
        float b11 = m22 * m33 - m23 * m32;

        float det = b00 * b11 - b01 * b10 + b02 * b09 + b03 * b08 - b04 * b07 + b05 * b06;
        if (Math.abs(det) < 1e-8f) {
            setIdentity(out);
            return false;
        }

        float invDet = 1.0f / det;

        out[0]  = ( m11 * b11 - m12 * b10 + m13 * b09) * invDet;
        out[1]  = (-m01 * b11 + m02 * b10 - m03 * b09) * invDet;
        out[2]  = ( m31 * b05 - m32 * b04 + m33 * b03) * invDet;
        out[3]  = (-m21 * b05 + m22 * b04 - m23 * b03) * invDet;
        out[4]  = (-m10 * b11 + m12 * b08 - m13 * b07) * invDet;
        out[5]  = ( m00 * b11 - m02 * b08 + m03 * b07) * invDet;
        out[6]  = (-m30 * b05 + m32 * b02 - m33 * b01) * invDet;
        out[7]  = ( m20 * b05 - m22 * b02 + m23 * b01) * invDet;
        out[8]  = ( m10 * b10 - m11 * b08 + m13 * b06) * invDet;
        out[9]  = (-m00 * b10 + m01 * b08 - m03 * b06) * invDet;
        out[10] = ( m30 * b04 - m31 * b02 + m33 * b00) * invDet;
        out[11] = (-m20 * b04 + m21 * b02 - m23 * b00) * invDet;
        out[12] = (-m10 * b09 + m11 * b07 - m12 * b06) * invDet;
        out[13] = ( m00 * b09 - m01 * b07 + m02 * b06) * invDet;
        out[14] = (-m30 * b03 + m31 * b01 - m32 * b00) * invDet;
        out[15] = ( m20 * b03 - m21 * b01 + m22 * b00) * invDet;

        return true;
    }

    /**
     * Builds an orthographic projection matrix in column-major OpenGL convention.
     */
    public static void ortho(float left, float right, float bottom, float top, float near, float far, float[] out) {
        setIdentity(out);
        float rl = right - left;
        float tb = top - bottom;
        float fn = far - near;
        if (Math.abs(rl) < 1e-6f || Math.abs(tb) < 1e-6f || Math.abs(fn) < 1e-6f) {
            return;
        }
        out[0]  = 2.0f / rl;
        out[5]  = 2.0f / tb;
        out[10] = -2.0f / fn;
        out[12] = -(right + left) / rl;
        out[13] = -(top + bottom) / tb;
        out[14] = -(far + near) / fn;
    }

    /**
     * Builds a look-at view matrix in column-major OpenGL convention.
     */
    public static void lookAt(float eyeX, float eyeY, float eyeZ,
                              float centerX, float centerY, float centerZ,
                              float upX, float upY, float upZ,
                              float[] out) {
        float fx = centerX - eyeX;
        float fy = centerY - eyeY;
        float fz = centerZ - eyeZ;
        float fLen = (float) Math.sqrt(fx * fx + fy * fy + fz * fz);
        if (fLen < 1e-6f) {
            setIdentity(out);
            return;
        }
        fx /= fLen;
        fy /= fLen;
        fz /= fLen;

        // s = normalize(f x up)
        float sx = fy * upZ - fz * upY;
        float sy = fz * upX - fx * upZ;
        float sz = fx * upY - fy * upX;
        float sLen = (float) Math.sqrt(sx * sx + sy * sy + sz * sz);
        if (sLen < 1e-6f) {
            // Degenerate up vector; pick fallback perpendicular axis
            upX = Math.abs(fx) < 0.9f ? 1.0f : 0.0f;
            upY = 0.0f;
            upZ = Math.abs(fx) < 0.9f ? 0.0f : 1.0f;
            sx = fy * upZ - fz * upY;
            sy = fz * upX - fx * upZ;
            sz = fx * upY - fy * upX;
            sLen = (float) Math.sqrt(sx * sx + sy * sy + sz * sz);
        }
        sx /= sLen;
        sy /= sLen;
        sz /= sLen;

        // u = s x f
        float ux = sy * fz - sz * fy;
        float uy = sz * fx - sx * fz;
        float uz = sx * fy - sy * fx;

        out[0] = sx;  out[4] = sy;  out[8]  = sz;  out[12] = -(sx * eyeX + sy * eyeY + sz * eyeZ);
        out[1] = ux;  out[5] = uy;  out[9]  = uz;  out[13] = -(ux * eyeX + uy * eyeY + uz * eyeZ);
        out[2] = -fx; out[6] = -fy; out[10] = -fz; out[14] =  (fx * eyeX + fy * eyeY + fz * eyeZ);
        out[3] = 0f;  out[7] = 0f;  out[11] = 0f;  out[15] = 1.0f;
    }

    /**
     * Projects a 3D world-space direction vector (x, y, z, 0) or point (x, y, z, 1) through a 4x4 column-major matrix.
     */
    public static void transformVec4(float[] m, float x, float y, float z, float w, float[] out4) {
        out4[0] = m[0] * x + m[4] * y + m[8]  * z + m[12] * w;
        out4[1] = m[1] * x + m[5] * y + m[9]  * z + m[13] * w;
        out4[2] = m[2] * x + m[6] * y + m[10] * z + m[14] * w;
        out4[3] = m[3] * x + m[7] * y + m[11] * z + m[15] * w;
    }
}
