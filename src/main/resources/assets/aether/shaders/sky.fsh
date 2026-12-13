#version 120

uniform vec3 uSunDir;
uniform vec3 uMoonDir;
uniform vec3 uFogColor;
uniform float uDayFactor;
uniform float uTwilightFactor;
uniform float uRainStrength;
uniform float uTime;

varying vec3 vWorldDir;

float hash21(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float bayer4x4(vec2 fragCoord) {
    vec2 p = mod(floor(fragCoord), 4.0);
    int idx = int(p.x) + int(p.y) * 4;
    if (idx == 0) return 0.0 / 16.0;
    if (idx == 1) return 8.0 / 16.0;
    if (idx == 2) return 2.0 / 16.0;
    if (idx == 3) return 10.0 / 16.0;
    if (idx == 4) return 12.0 / 16.0;
    if (idx == 5) return 4.0 / 16.0;
    if (idx == 6) return 14.0 / 16.0;
    if (idx == 7) return 6.0 / 16.0;
    if (idx == 8) return 3.0 / 16.0;
    if (idx == 9) return 11.0 / 16.0;
    if (idx == 10) return 1.0 / 16.0;
    if (idx == 11) return 9.0 / 16.0;
    if (idx == 12) return 15.0 / 16.0;
    if (idx == 13) return 7.0 / 16.0;
    if (idx == 14) return 13.0 / 16.0;
    return 5.0 / 16.0;
}

void main() {
    vec3 dir = normalize(vWorldDir);
    float up = clamp(dir.y, 0.0, 1.0);

    // Soft atmospheric sky palette matching warm peach-gold atmospheric reference
    vec3 dayZenith = vec3(0.24, 0.50, 0.86);
    vec3 dayHorizon = vec3(0.84, 0.82, 0.84);
    vec3 nightZenith = vec3(0.012, 0.022, 0.062);
    vec3 nightHorizon = vec3(0.050, 0.080, 0.165);
    vec3 twiHorizon = vec3(1.00, 0.68, 0.54);
    vec3 twiZenith = vec3(0.56, 0.50, 0.68);

    vec3 zenith = mix(nightZenith, dayZenith, uDayFactor);
    zenith = mix(zenith, twiZenith, uTwilightFactor * 0.52);

    vec3 horizon = mix(nightHorizon, dayHorizon, uDayFactor);
    horizon = mix(horizon, twiHorizon, max(uTwilightFactor * 0.85, uDayFactor * 0.32));

    // Smooth storm overcast blending
    vec3 stormColor = mix(vec3(0.14, 0.16, 0.21), vec3(0.46, 0.50, 0.56), uDayFactor);
    zenith = mix(zenith, stormColor * 0.86, uRainStrength * 0.80);
    horizon = mix(horizon, mix(uFogColor, stormColor, 0.5), uRainStrength * 0.74);

    float grad = pow(1.0 - up, 1.9);
    vec3 sky = mix(zenith, horizon, grad);

    // Wide warm Mie atmospheric glow around sun + crisp disc (gives the hazy peach-gold sky look)
    float sunCos = max(dot(dir, normalize(uSunDir)), 0.0);
    float mieWide = pow(sunCos, 2.2) * (0.28 + 0.34 * uTwilightFactor) * smoothstep(-0.08, 0.35, 1.0 - up);
    float sunHalo = pow(sunCos, 8.0) * 0.36 + pow(sunCos, 72.0) * 0.62;
    float sunDisc = smoothstep(0.9985, 0.9994, sunCos);
    vec3 sunCol = mix(vec3(1.0, 0.64, 0.44), vec3(1.0, 0.90, 0.76), uDayFactor);
    float sunVis = (1.0 - uRainStrength * 0.86) * smoothstep(-0.14, 0.08, uSunDir.y);
    sky += vec3(1.0, 0.74, 0.56) * mieWide * sunVis;
    sky += sunCol * (sunHalo + sunDisc * 1.25) * sunVis;

    // Moon glow, stars, and subtle low-cost night aurora veil
    float moonCos = max(dot(dir, normalize(uMoonDir)), 0.0);
    float moonHalo = pow(moonCos, 28.0) * 0.22 + smoothstep(0.9988, 0.9995, moonCos) * 0.55;
    float nightVis = (1.0 - uDayFactor) * (1.0 - uRainStrength * 0.90);
    sky += vec3(0.68, 0.78, 0.98) * moonHalo * nightVis * smoothstep(-0.08, 0.12, uMoonDir.y);

    if (nightVis > 0.05 && dir.y > 0.04) {
        float aurBand = sin(dir.x * 5.5 + uTime * 0.12 + sin(dir.z * 3.2 - uTime * 0.08));
        float aurMask = smoothstep(0.25, 0.95, aurBand) * smoothstep(0.12, 0.55, dir.y) * (1.0 - smoothstep(0.60, 0.95, dir.y));
        sky += mix(vec3(0.08, 0.55, 0.42), vec3(0.18, 0.40, 0.72), dir.x * 0.5 + 0.5) * aurMask * nightVis * 0.14;

        vec2 starUv = floor((dir.xz / (dir.y + 0.35)) * 185.0);
        float starRnd = hash21(starUv);
        if (starRnd > 0.9942) {
            float twinkle = 0.65 + 0.35 * sin(uTime * 2.5 + starRnd * 100.0);
            float starMask = smoothstep(0.05, 0.35, dir.y) * nightVis;
            sky += vec3(0.86, 0.92, 1.0) * twinkle * starMask * 0.78;
        }
    }

    // Smooth horizon-to-fog blending + ordered 4x4 Bayer dither (opaque alpha=1.0 prevents vanilla sky bleed)
    sky = mix(uFogColor, sky, smoothstep(-0.04, 0.24, dir.y));
    sky += (bayer4x4(gl_FragCoord.xy) - 0.5) / 160.0;

    gl_FragColor = vec4(max(sky, vec3(0.0)), 1.0);
}
