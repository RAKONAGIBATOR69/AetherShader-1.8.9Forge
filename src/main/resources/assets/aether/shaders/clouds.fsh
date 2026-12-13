#version 120

uniform vec3 uSunDir;
uniform vec3 uFogColor;
uniform float uTime;
uniform float uCloudSpeed;
uniform float uDayFactor;
uniform float uTwilightFactor;
uniform float uRainStrength;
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

// Sculpted 3D cloud density combining soft voxel blocks with fluffy FBM detail
float cloudShape2D(vec2 uv) {
    vec2 blockUv = floor(uv * 2.2) / 2.2;
    float blocky = valueNoise(blockUv);
    float smoothN = valueNoise(uv) * 0.64 + valueNoise(uv * 2.15 + vec2(3.1, 1.7)) * 0.36;
    return mix(smoothN, blocky, 0.36);
}

void main() {
    vec3 dir = normalize(vLocalPos);
    if (dir.y <= 0.02) {
        discard;
    }

    vec2 windShift = vec2(uTime * 0.016 * uCloudSpeed, uTime * 0.005 * uCloudSpeed);
    float coverage = mix(0.51, 0.35, uRainStrength);

    float density = 0.0;
    float lightTerm = 0.65;
    float transmittance = 1.0;

    if (uVolumetric == 1) {
        // Bayer-jittered 3D raymarch across virtual cloud thickness (4-10 steps with early exit)
        vec3 stepVec = dir / max(dir.y, 0.18);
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
            // Flat cloud base, rounded puffy dome top
            float heightProfile = smoothstep(0.0, 0.22, h) * (1.0 - smoothstep(0.45, 1.0, h));

            vec2 sampleUv = (vWorldPos.xz + stepVec.xz * (h * 26.0)) * 0.0068 + windShift;
            float n = cloudShape2D(sampleUv);
            float sliceDensity = smoothstep(coverage, coverage + 0.18, n) * heightProfile;

            if (sliceDensity > 0.01) {
                float stepAlpha = clamp(sliceDensity * invSteps * 2.6, 0.0, 0.85);
                // Directional self-shadow sample toward sun
                float nSun = cloudShape2D(sampleUv + uSunDir.xz * 0.055);
                float selfLight = clamp(0.42 + h * 0.45 - (nSun - n) * 1.8, 0.22, 1.0);

                litAccum += selfLight * stepAlpha * transmittance;
                weightSum += stepAlpha * transmittance;
                transmittance *= (1.0 - stepAlpha);
            }
        }
        density = clamp(1.0 - transmittance, 0.0, 0.94);
        lightTerm = (weightSum > 0.001) ? clamp(litAccum / weightSum, 0.25, 1.0) : 0.65;
    } else {
        // Ultra-fast single-tap clouds for Potato profile
        vec2 uv = vWorldPos.xz * 0.0068 + windShift;
        float n = cloudShape2D(uv);
        density = smoothstep(coverage, coverage + 0.16, n) * 0.86;
        float nSun = cloudShape2D(uv + uSunDir.xz * 0.045);
        lightTerm = clamp(1.0 - (nSun - n) * 2.2, 0.35, 1.0);
    }

    if (density < 0.015) {
        discard;
    }

    // Sun/moon forward-scattering silver lining when looking near sun
    float sunCos = max(dot(dir, normalize(uSunDir)), 0.0);
    float silverLining = pow(sunCos, 8.0) * (1.0 - uRainStrength * 0.8) * 0.45;

    float distFade = 1.0 - smoothstep(140.0, 320.0, length(vLocalPos.xz));
    float horizonFade = smoothstep(0.025, 0.24, dir.y);
    density *= distFade * horizonFade;

    vec3 dayCloud = mix(vec3(0.56, 0.65, 0.82), vec3(1.0, 0.99, 0.97), lightTerm);
    vec3 nightCloud = vec3(0.06, 0.09, 0.18) * (0.60 + 0.40 * lightTerm);
    vec3 twiCloud = vec3(0.98, 0.56, 0.34) * (0.50 + 0.50 * lightTerm);

    vec3 cloudCol = mix(nightCloud, dayCloud, uDayFactor);
    cloudCol = mix(cloudCol, twiCloud, uTwilightFactor * 0.74);
    cloudCol = mix(cloudCol, vec3(0.32, 0.35, 0.40), uRainStrength * 0.68);
    cloudCol += mix(vec3(1.0, 0.58, 0.28), vec3(1.0, 0.96, 0.85), uDayFactor) * silverLining * (1.0 - density * 0.45);
    cloudCol = mix(uFogColor, cloudCol, smoothstep(0.03, 0.28, dir.y));

    gl_FragColor = vec4(cloudCol, density);
}
