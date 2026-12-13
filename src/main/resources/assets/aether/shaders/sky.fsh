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

void main() {
    vec3 dir = normalize(vWorldDir);
    float up = clamp(dir.y, 0.0, 1.0);

    // Zenith and horizon colors across night / twilight / day
    vec3 dayZenith = vec3(0.18, 0.44, 0.85);
    vec3 dayHorizon = vec3(0.62, 0.80, 0.96);
    vec3 nightZenith = vec3(0.015, 0.025, 0.065);
    vec3 nightHorizon = vec3(0.05, 0.08, 0.16);
    vec3 twiHorizon = vec3(0.95, 0.50, 0.28);

    vec3 zenith = mix(nightZenith, dayZenith, uDayFactor);
    vec3 horizon = mix(nightHorizon, dayHorizon, uDayFactor);
    horizon = mix(horizon, twiHorizon, uTwilightFactor * 0.75);

    // Storm overcast blending
    vec3 stormColor = mix(vec3(0.14, 0.16, 0.20), vec3(0.45, 0.50, 0.56), uDayFactor);
    zenith = mix(zenith, stormColor * 0.85, uRainStrength * 0.78);
    horizon = mix(horizon, mix(uFogColor, stormColor, 0.5), uRainStrength * 0.72);

    float grad = pow(1.0 - up, 2.4);
    vec3 sky = mix(zenith, horizon, grad);

    // Sun disc + Mie forward glow
    float sunCos = max(dot(dir, normalize(uSunDir)), 0.0);
    float sunHalo = pow(sunCos, 10.0) * 0.35 + pow(sunCos, 96.0) * 0.65;
    float sunDisc = smoothstep(0.9985, 0.9994, sunCos);
    vec3 sunCol = mix(vec3(1.0, 0.55, 0.25), vec3(1.0, 0.95, 0.82), uDayFactor);
    float sunVis = (1.0 - uRainStrength * 0.85) * smoothstep(-0.10, 0.10, uSunDir.y);
    sky += sunCol * (sunHalo + sunDisc * 1.4) * sunVis;

    // Moon glow + subtle night stars
    float moonCos = max(dot(dir, normalize(uMoonDir)), 0.0);
    float moonHalo = pow(moonCos, 32.0) * 0.22 + smoothstep(0.9988, 0.9995, moonCos) * 0.55;
    float nightVis = (1.0 - uDayFactor) * (1.0 - uRainStrength * 0.9);
    sky += vec3(0.68, 0.78, 0.98) * moonHalo * nightVis * smoothstep(-0.08, 0.12, uMoonDir.y);

    if (nightVis > 0.05 && dir.y > 0.05) {
        vec2 starUv = floor((dir.xz / (dir.y + 0.35)) * 180.0);
        float starRnd = hash21(starUv);
        if (starRnd > 0.9945) {
            float twinkle = 0.65 + 0.35 * sin(uTime * 2.5 + starRnd * 100.0);
            float starMask = smoothstep(0.05, 0.35, dir.y) * nightVis;
            sky += vec3(0.85, 0.90, 1.0) * twinkle * starMask * 0.75;
        }
    }

    // Soft blend above horizon so vanilla horizon below y=0 stays seamless
    float alpha = smoothstep(-0.05, 0.18, dir.y) * 0.72;
    gl_FragColor = vec4(sky, alpha);
}
