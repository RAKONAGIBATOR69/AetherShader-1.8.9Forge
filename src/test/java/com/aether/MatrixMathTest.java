package com.aether;

import com.aether.util.MatrixMath;
import org.junit.Test;

import static org.junit.Assert.*;

public class MatrixMathTest {

    @Test
    public void testIdentityAndInverse() {
        float[] proj = new float[16];
        MatrixMath.ortho(-30f, 30f, -30f, 30f, 1f, 80f, proj);

        float[] inv = new float[16];
        assertTrue(MatrixMath.invert(proj, inv));

        float[] prod = new float[16];
        MatrixMath.multiply(proj, inv, prod);

        for (int r = 0; r < 4; r++) {
            for (int c = 0; c < 4; c++) {
                float expected = (r == c) ? 1.0f : 0.0f;
                assertEquals(expected, prod[c * 4 + r], 1e-4f);
            }
        }
    }

    @Test
    public void testLookAtCombinedWithOrtho() {
        float[] view = new float[16];
        float[] proj = new float[16];
        float[] vp = new float[16];
        float[] inv = new float[16];

        MatrixMath.lookAt(10f, 20f, 5f, 0f, 0f, 0f, 0f, 1f, 0f, view);
        MatrixMath.ortho(-24f, 24f, -24f, 24f, 1f, 64f, proj);
        MatrixMath.multiply(proj, view, vp);

        assertTrue(MatrixMath.invert(vp, inv));

        float[] check = new float[16];
        MatrixMath.multiply(vp, inv, check);
        assertEquals(1.0f, check[0], 1e-3f);
        assertEquals(1.0f, check[5], 1e-3f);
        assertEquals(1.0f, check[10], 1e-3f);
        assertEquals(1.0f, check[15], 1e-3f);
    }

    @Test
    public void testSingularMatrixFallsBackToIdentity() {
        float[] zero = new float[16];
        float[] out = new float[16];
        assertFalse(MatrixMath.invert(zero, out));
        assertEquals(1.0f, out[0], 1e-6f);
        assertEquals(1.0f, out[15], 1e-6f);
    }
}
