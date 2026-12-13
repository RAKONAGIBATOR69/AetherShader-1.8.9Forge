package com.aether;

import com.aether.util.TimeOfDayMath;
import org.junit.Test;

import static org.junit.Assert.*;

public class TimeOfDayMathTest {

    @Test
    public void testNoonAndMidnightSunDirections() {
        float[] sun = new float[3];

        // Celestial angle 0.0 = noon (sun high +Y)
        TimeOfDayMath.computeSunDirection(0.0f, sun);
        assertTrue(sun[1] > 0.9f);
        assertEquals(1.0f, TimeOfDayMath.computeDayFactor(sun[1]), 1e-4f);

        // Celestial angle 0.5 = midnight (sun below horizon -Y)
        TimeOfDayMath.computeSunDirection(0.5f, sun);
        assertTrue(sun[1] < -0.9f);
        assertEquals(0.0f, TimeOfDayMath.computeDayFactor(sun[1]), 1e-4f);
    }

    @Test
    public void testTwilightPeaksNearHorizon() {
        float horizon = TimeOfDayMath.computeTwilightFactor(0.0f);
        float noon = TimeOfDayMath.computeTwilightFactor(0.95f);
        assertEquals(1.0f, horizon, 1e-4f);
        assertEquals(0.0f, noon, 1e-4f);
    }

    @Test
    public void testStormDesaturatesFogColor() {
        float[] clearFog = new float[3];
        float[] stormFog = new float[3];
        TimeOfDayMath.computeFogColor(0.8f, 0.0f, clearFog);
        TimeOfDayMath.computeFogColor(0.8f, 1.0f, stormFog);

        float clearChroma = Math.abs(clearFog[2] - clearFog[0]);
        float stormChroma = Math.abs(stormFog[2] - stormFog[0]);
        assertTrue("Storm fog should be less saturated than clear sky fog", stormChroma < clearChroma);
    }
}
