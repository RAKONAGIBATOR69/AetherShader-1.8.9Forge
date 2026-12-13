#version 120

uniform sampler2D uScene;
uniform sampler2D uDepth;
uniform vec2 uLightScreenPos;
uniform vec3 uRayColor;
uniform int uSamples;
uniform float uStrength;
uniform int uHasDepth;

varying vec2 vTexCoord;

void main() {
    vec4 base = texture2D(uScene, vTexCoord);
    if (uStrength <= 0.001 || uHasDepth == 0) {
        gl_FragColor = base;
        return;
    }

    int count = uSamples;
    if (count > 24) count = 24;
    if (count < 4) count = 4;

    vec2 delta = (vTexCoord - uLightScreenPos) * (0.78 / float(count));
    vec2 coord = vTexCoord;
    float illumDecay = 1.0;
    float accum = 0.0;

    for (int i = 0; i < 24; i++) {
        if (i >= count) break;
        coord -= delta;
        vec2 clamped = clamp(coord, 0.001, 0.999);
        float d = texture2D(uDepth, clamped).r;
        // Sky pixels (near 1.0 depth) emit shafts; terrain blocks occlude them
        float isSky = step(0.9985, d);
        vec3 sCol = texture2D(uScene, clamped).rgb;
        float lum = dot(sCol, vec3(0.299, 0.587, 0.114));
        accum += isSky * lum * illumDecay;
        illumDecay *= 0.92;
    }

    float radialFade = 1.0 - smoothstep(0.05, 1.15, length(vTexCoord - uLightScreenPos));
    float shaft = (accum / float(count)) * uStrength * radialFade;
    vec3 result = base.rgb + uRayColor * shaft;
    gl_FragColor = vec4(result, base.a);
}
