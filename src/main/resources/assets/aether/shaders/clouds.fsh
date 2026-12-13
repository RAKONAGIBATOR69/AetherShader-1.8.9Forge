#version 120

uniform vec3 uSunDir;
uniform float uTime;
uniform float uCloudSpeed;
uniform float uDayFactor;
uniform float uTwilightFactor;
uniform float uRainStrength;
uniform int uVolumetric;
uniform int uSteps;

varying vec3 vWorldPos;
varying vec3 vLocalPos;

float hash2(vec2 p) {
    return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453123);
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

float fbmClouds(vec2 p) {
    float v = 0.0;
    v += 0.55 * valueNoise(p);
    v += 0.30 * valueNoise(p * 2.07 + vec2(3.1, 1.7));
    v += 0.15 * valueNoise(p * 4.13 + vec2(7.4, 5.2));
    return v;
}

void main() {
    vec3 dir = normalize(vLocalPos);
    if (dir.y <= 0.02) {
        discard;
    }

    vec2 windShift = vec2(uTime * 0.018 * uCloudSpeed, uTime * 0.007 * uCloudSpeed);
    float coverage = mix(0.49, 0.34, uRainStrength);

    float density = 0.0;
    float lightTerm = 0.65;

    if (uVolumetric == 1) {
        // Low-cost multi-slice parallax cloud thickness for High profile
        vec3 stepVec = dir / max(dir.y, 0.15);
        int steps = uSteps;
        if (steps > 12) steps = 12;
        if (steps < 4) steps = 4;
        float accum = 0.0;
        float sunSampleAccum = 0.0;
        for (int i = 0; i < 12; i++) {
            if (i >= steps) break;
            float layerH = float(i) / float(steps);
            vec2 sampleUv = (vWorldPos.xz + stepVec.xz * (layerH * 28.0)) * 0.0065 + windShift;
            float n = fbmClouds(sampleUv);
            float slice = smoothstep(coverage, coverage + 0.24, n);
            accum += slice * (1.0 - layerH * 0.35);

            vec2 sunUv = sampleUv + uSunDir.xz * 0.06;
            sunSampleAccum += smoothstep(coverage, coverage + 0.24, fbmClouds(sunUv));
        }
        density = clamp(accum / float(steps) * 1.65, 0.0, 0.92);
        lightTerm = clamp(1.0 - (sunSampleAccum / float(steps)) * 0.55, 0.30, 1.0);
    } else {
        // Fast single-eval + 1-tap shadow offset for Potato/Low/Balanced
        vec2 uv = vWorldPos.xz * 0.0065 + windShift;
        float n = fbmClouds(uv);
        density = smoothstep(coverage, coverage + 0.25, n) * 0.85;
        float nSun = fbmClouds(uv + uSunDir.xz * 0.045);
        lightTerm = clamp(1.0 - (nSun - n) * 2.0, 0.35, 1.0);
    }

    if (density < 0.02) {
        discard;
    }

    float distFade = 1.0 - smoothstep(140.0, 320.0, length(vLocalPos.xz));
    density *= distFade;

    vec3 dayCloud = mix(vec3(0.68, 0.74, 0.84), vec3(1.0, 0.99, 0.96), lightTerm);
    vec3 nightCloud = vec3(0.08, 0.11, 0.20) * (0.6 + 0.4 * lightTerm);
    vec3 twiCloud = vec3(0.98, 0.58, 0.38) * (0.55 + 0.45 * lightTerm);

    vec3 cloudCol = mix(nightCloud, dayCloud, uDayFactor);
    cloudCol = mix(cloudCol, twiCloud, uTwilightFactor * 0.68);
    cloudCol = mix(cloudCol, vec3(0.32, 0.35, 0.40), uRainStrength * 0.65);

    gl_FragColor = vec4(cloudCol, density);
}
