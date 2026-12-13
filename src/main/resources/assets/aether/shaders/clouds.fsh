#version 120

uniform vec3 uSunDir;
uniform vec3 uFogColor;
uniform float uTime;
uniform float uCloudSpeed;
uniform float uDayFactor;
uniform float uTwilightFactor;
uniform float uRainStrength;
uniform float uMaxDist;
uniform int uVolumetric;
uniform int uSteps;

varying vec3 vWorldPos;
varying vec3 vLocalPos;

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

float hash2(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

float valueNoise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    float a = hash2(i);
    float b = hash2(i + vec2(1.0, 0.0));
    float c = hash2(i + vec2(0.0, 1.0));
    float d = hash2(i + vec2(1.0, 1.0));
    return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
}

// Smooth organic 3D volumetric FBM cloud field (no blocky grid artifacts)
float cloudShape2D(vec2 uv) {
    float n1 = valueNoise(uv);
    float n2 = valueNoise(uv * 2.12 + vec2(3.1, 1.7));
    float n3 = valueNoise(uv * 4.35 - vec2(1.9, 4.3));
    return n1 * 0.60 + n2 * 0.28 + n3 * 0.12;
}

void main() {
    vec3 dir = normalize(vLocalPos);
    if (dir.y <= 0.025) {
        discard;
    }

    vec2 windShift = vec2(uTime * 0.015 * uCloudSpeed, uTime * 0.005 * uCloudSpeed);
    float coverage = mix(0.54, 0.36, uRainStrength);

    float density = 0.0;
    float lightTerm = 0.65;
    float transmittance = 1.0;

    if (uVolumetric == 1) {
        vec3 stepVec = dir / max(dir.y, 0.22);
        int steps = uSteps;
        if (steps > 10) steps = 10;
        if (steps < 4) steps = 4;

        float jitter = bayer4x4(gl_FragCoord.xy);
        float invSteps = 1.0 / float(steps);
        float litAccum = 0.0;
        float weightSum = 0.0;

        for (int i = 0; i < 10; i++) {
            if (i >= steps || transmittance < 0.04) break;
            float h = (float(i) + jitter) * invSteps;
            float heightProfile = smoothstep(0.0, 0.24, h) * (1.0 - smoothstep(0.42, 1.0, h));

            vec2 sampleUv = (vWorldPos.xz + stepVec.xz * (h * 22.0)) * 0.0062 + windShift;
            float n = cloudShape2D(sampleUv);
            float sliceDensity = smoothstep(coverage, coverage + 0.20, n) * heightProfile;

            if (sliceDensity > 0.01) {
                float stepAlpha = clamp(sliceDensity * invSteps * 2.4, 0.0, 0.80);
                float nSun = cloudShape2D(sampleUv + uSunDir.xz * 0.055);
                float selfLight = clamp(0.45 + h * 0.42 - (nSun - n) * 1.7, 0.25, 1.0);

                litAccum += selfLight * stepAlpha * transmittance;
                weightSum += stepAlpha * transmittance;
                transmittance *= (1.0 - stepAlpha);
            }
        }
        density = clamp(1.0 - transmittance, 0.0, 0.88);
        lightTerm = (weightSum > 0.001) ? clamp(litAccum / weightSum, 0.28, 1.0) : 0.68;
    } else {
        vec2 uv = vWorldPos.xz * 0.0062 + windShift;
        float n = cloudShape2D(uv);
        density = smoothstep(coverage, coverage + 0.18, n) * 0.78;
        float nSun = cloudShape2D(uv + uSunDir.xz * 0.045);
        lightTerm = clamp(1.0 - (nSun - n) * 2.0, 0.35, 1.0);
    }

    if (density < 0.012) {
        discard;
    }

    float maxD = max(uMaxDist, 80.0);
    float horizDist = length(vLocalPos.xz);
    float distFade = 1.0 - smoothstep(maxD * 0.48, maxD * 0.96, horizDist);
    float horizonFade = smoothstep(0.03, 0.26, dir.y);
    density *= distFade * horizonFade;
    if (density < 0.01) {
        discard;
    }

    float sunCos = max(dot(dir, normalize(uSunDir)), 0.0);
    float silverLining = pow(sunCos, 6.0) * (1.0 - uRainStrength * 0.8) * 0.42;

    vec3 dayCloud = mix(vec3(0.62, 0.68, 0.82), vec3(1.0, 0.96, 0.92), lightTerm);
    vec3 nightCloud = vec3(0.06, 0.09, 0.17) * (0.60 + 0.40 * lightTerm);
    vec3 twiCloud = vec3(1.00, 0.72, 0.58) * (0.55 + 0.45 * lightTerm);

    vec3 cloudCol = mix(nightCloud, dayCloud, uDayFactor);
    cloudCol = mix(cloudCol, twiCloud, max(uTwilightFactor * 0.82, uDayFactor * 0.18));
    cloudCol = mix(cloudCol, vec3(0.36, 0.38, 0.43), uRainStrength * 0.68);
    cloudCol += mix(vec3(1.0, 0.68, 0.48), vec3(1.0, 0.92, 0.80), uDayFactor) * silverLining * (1.0 - density * 0.45);
    cloudCol = mix(uFogColor, cloudCol, smoothstep(0.04, 0.28, dir.y));

    gl_FragColor = vec4(cloudCol, density);
}
