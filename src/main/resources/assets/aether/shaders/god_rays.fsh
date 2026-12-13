#version 120

uniform sampler2D uScene;
uniform sampler2D uDepth;
uniform vec2 uLightScreenPos;
uniform vec2 uTexelSize;
uniform float uAspect;
uniform vec3 uRayColor;
uniform int uSamples;
uniform float uStrength;
uniform int uHasDepth;
uniform int uIsSun;
uniform int uLensFlareEnabled;
uniform float uLensFlareStrength;

varying vec2 vTexCoord;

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

float circleGhost(vec2 uv, vec2 center, float radius, float aspect) {
    vec2 d = uv - center;
    d.x *= aspect;
    float dist = length(d);
    return smoothstep(radius, radius * 0.25, dist) * 0.65 + smoothstep(radius * 0.92, radius, dist) * (1.0 - smoothstep(radius, radius * 1.08, dist)) * 0.35;
}

void main() {
    vec4 base = texture2D(uScene, vTexCoord);
    if ((uStrength <= 0.001 && uLensFlareEnabled == 0) || uHasDepth == 0) {
        gl_FragColor = base;
        return;
    }

    vec3 result = base.rgb;
    float dither = bayer4x4(gl_FragCoord.xy);

    // 1. Bayer-jittered crepuscular rays filtering smoothly through tree leaves & gaps
    if (uStrength > 0.001) {
        int count = uSamples;
        if (count > 24) count = 24;
        if (count < 4) count = 4;

        vec2 delta = (vTexCoord - uLightScreenPos) * (0.82 / float(count));
        vec2 coord = vTexCoord - delta * dither;
        float illumDecay = 1.0;
        float accum = 0.0;

        for (int i = 0; i < 24; i++) {
            if (i >= count) break;
            coord -= delta;
            vec2 clamped = clamp(coord, 0.001, 0.999);
            float d = texture2D(uDepth, clamped).r;
            // Sky gaps inside alpha-cutout leaves (depth near 1.0) pass crepuscular light shafts
            float isSky = smoothstep(0.9965, 0.9992, d);
            vec3 sCol = texture2D(uScene, clamped).rgb;
            float lum = clamp(dot(sCol, vec3(0.299, 0.587, 0.114)), 0.15, 1.35);
            accum += isSky * lum * illumDecay;
            illumDecay *= 0.925;
        }

        vec2 aspectDelta = vTexCoord - uLightScreenPos;
        aspectDelta.x *= uAspect;
        float radialFade = 1.0 - smoothstep(0.05, 1.35, length(aspectDelta));
        float shaft = (accum / float(count)) * uStrength * radialFade;
        result += uRayColor * shaft;
    }

    // 2. Soft 5-tap leaf/terrain occluded sun & moon lens flare (glare + bokeh ghosts)
    if (uLensFlareEnabled == 1 && uLensFlareStrength > 0.001) {
        float vis = 0.0;
        vec2 pStep = uTexelSize * 8.0;
        vis += smoothstep(0.9965, 0.9992, texture2D(uDepth, clamp(uLightScreenPos, 0.002, 0.998)).r);
        vis += smoothstep(0.9965, 0.9992, texture2D(uDepth, clamp(uLightScreenPos + vec2( pStep.x, 0.0), 0.002, 0.998)).r);
        vis += smoothstep(0.9965, 0.9992, texture2D(uDepth, clamp(uLightScreenPos + vec2(-pStep.x, 0.0), 0.002, 0.998)).r);
        vis += smoothstep(0.9965, 0.9992, texture2D(uDepth, clamp(uLightScreenPos + vec2(0.0,  pStep.y), 0.002, 0.998)).r);
        vis += smoothstep(0.9965, 0.9992, texture2D(uDepth, clamp(uLightScreenPos + vec2(0.0, -pStep.y), 0.002, 0.998)).r);
        vis *= 0.20;

        float screenFade = smoothstep(-0.15, 0.12, uLightScreenPos.x) * (1.0 - smoothstep(0.88, 1.15, uLightScreenPos.x))
                         * smoothstep(-0.15, 0.12, uLightScreenPos.y) * (1.0 - smoothstep(0.88, 1.15, uLightScreenPos.y));
        float flareVis = vis * screenFade * uLensFlareStrength;

        if (flareVis > 0.005) {
            vec2 toSun = vTexCoord - uLightScreenPos;
            toSun.x *= uAspect;
            float sunDist = length(toSun);

            // Soft sun corona + horizontal optical streak
            float corona = exp(-sunDist * 7.5) * 0.42;
            float streak = exp(-abs(vTexCoord.y - uLightScreenPos.y) * 52.0) * exp(-abs(vTexCoord.x - uLightScreenPos.x) * 3.8) * 0.34;
            vec3 glare = uRayColor * (corona + streak);

            // Subtle optical iris ghosts along light->center axis (sun only)
            if (uIsSun == 1) {
                vec2 axis = vec2(0.5) - uLightScreenPos;
                float g1 = circleGhost(vTexCoord, uLightScreenPos + axis * 0.55, 0.032, uAspect);
                float g2 = circleGhost(vTexCoord, uLightScreenPos + axis * 1.25, 0.048, uAspect);
                float g3 = circleGhost(vTexCoord, uLightScreenPos + axis * 1.75, 0.024, uAspect);
                glare += vec3(1.0, 0.78, 0.45) * g1 * 0.10;
                glare += vec3(0.48, 0.82, 1.0) * g2 * 0.08;
                glare += vec3(0.92, 0.62, 0.40) * g3 * 0.07;
            }

            result += glare * flareVis;
        }
    }

    gl_FragColor = vec4(result, base.a);
}
