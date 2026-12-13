package com.aether.util;

/**
 * Pure Java celestial and atmospheric lighting math based on Minecraft celestial angle [0..1].
 * Safe to unit test outside Minecraft/OpenGL.
 */
public final class TimeOfDayMath {

    private TimeOfDayMath() {
    }

    /**
     * Computes normalized sun direction vector from Minecraft celestialAngle (0 = noon, 0.25 = sunset, 0.5 = midnight, 0.75 = sunrise).
     */
    public static void computeSunDirection(float celestialAngle, float[] outVec3) {
        double radians = celestialAngle * Math.PI * 2.0;
        // In Minecraft 1.8.9, sun rotates in the XY plane (east-west along X, zenith along Y) with slight Z tilt
        float x = (float) (-Math.sin(radians));
        float y = (float) (Math.cos(radians));
        float z = 0.22f;
        float len = (float) Math.sqrt(x * x + y * y + z * z);
        if (len < 1e-6f) {
            outVec3[0] = 0.0f;
            outVec3[1] = 1.0f;
            outVec3[2] = 0.0f;
            return;
        }
        outVec3[0] = x / len;
        outVec3[1] = y / len;
        outVec3[2] = z / len;
    }

    /**
     * Returns smooth day factor in [0, 1], where 1 is full noon and 0 is deep night.
     */
    public static float computeDayFactor(float sunY) {
        return smoothstep(-0.18f, 0.28f, sunY);
    }

    /**
     * Returns twilight (sunrise/sunset) weight in [0, 1], peaking near the horizon.
     */
    public static float computeTwilightFactor(float sunY) {
        float dist = Math.abs(sunY);
        float t = clamp(1.0f - dist / 0.30f, 0.0f, 1.0f);
        return t * t * (3.0f - 2.0f * t);
    }

    /**
     * Computes directional light color (RGB) given sun elevation and rain strength [0..1].
     */
    public static void computeLightColor(float sunY, float rainStrength, float[] outRgb) {
        float day = computeDayFactor(sunY);
        float twilight = computeTwilightFactor(sunY);

        // Night moon tint -> dawn/dusk warm peach-amber -> balanced natural daylight
        float nightR = 0.22f, nightG = 0.30f, nightB = 0.50f;
        float dayR = 1.00f, dayG = 0.93f, dayB = 0.84f;
        float twiR = 1.00f, twiG = 0.58f, twiB = 0.36f;

        float r = lerp(nightR, dayR, day);
        float g = lerp(nightG, dayG, day);
        float b = lerp(nightB, dayB, day);

        r = lerp(r, twiR, twilight * 0.78f);
        g = lerp(g, twiG, twilight * 0.78f);
        b = lerp(b, twiB, twilight * 0.78f);

        // Overcast storm desaturation
        float lum = r * 0.299f + g * 0.587f + b * 0.114f;
        float stormDesat = clamp(rainStrength * 0.55f, 0.0f, 0.7f);
        outRgb[0] = lerp(r, lum * 0.85f, stormDesat);
        outRgb[1] = lerp(g, lum * 0.88f, stormDesat);
        outRgb[2] = lerp(b, lum * 0.95f, stormDesat);
    }

    /**
     * Computes atmospheric horizon fog color (RGB) for time-of-day and weather.
     */
    public static void computeFogColor(float sunY, float rainStrength, float[] outRgb) {
        float day = computeDayFactor(sunY);
        float twilight = computeTwilightFactor(sunY);

        float nightR = 0.04f, nightG = 0.06f, nightB = 0.13f;
        float dayR = 0.84f, dayG = 0.78f, dayB = 0.76f;
        float twiR = 0.96f, twiG = 0.64f, twiB = 0.52f;

        float r = lerp(nightR, dayR, day);
        float g = lerp(nightG, dayG, day);
        float b = lerp(nightB, dayB, day);

        r = lerp(r, twiR, twilight * 0.80f);
        g = lerp(g, twiG, twilight * 0.80f);
        b = lerp(b, twiB, twilight * 0.80f);

        float storm = clamp(rainStrength * 0.65f, 0.0f, 0.8f);
        float stormGray = lerp(0.18f, 0.46f, day);
        outRgb[0] = lerp(r, stormGray * 0.92f, storm);
        outRgb[1] = lerp(g, stormGray * 0.96f, storm);
        outRgb[2] = lerp(b, stormGray * 1.05f, storm);
    }

    public static float lerp(float a, float b, float t) {
        return a + (b - a) * clamp(t, 0.0f, 1.0f);
    }

    public static float clamp(float v, float min, float max) {
        return v < min ? min : (v > max ? max : v);
    }

    public static float smoothstep(float edge0, float edge1, float x) {
        float t = clamp((x - edge0) / (edge1 - edge0), 0.0f, 1.0f);
        return t * t * (3.0f - 2.0f * t);
    }
}
