#version 120

uniform sampler2D uScene;
uniform sampler2D uBloom;
uniform int uBloomEnabled;
uniform float uBloomIntensity;
uniform int uVignetteEnabled;
uniform float uVignetteIntensity;
uniform float uGamma;
uniform float uSaturation;
uniform float uContrast;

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

void main() {
    vec4 src = texture2D(uScene, vTexCoord);
    vec3 col = src.rgb;

    if (uBloomEnabled == 1) {
        vec3 bloom = texture2D(uBloom, vTexCoord).rgb;
        col += bloom * uBloomIntensity * 0.75;
    }

    // Convert sRGB scene into linear light so tone mapping preserves deep foliage/shadows without washing out
    vec3 lin = pow(clamp(col, 0.0, 2.0), vec3(2.2));
    lin *= 0.88;

    // Filmic ACES curve in linear space
    vec3 x = max(lin, vec3(0.0));
    lin = (x * (2.51 * x + 0.03)) / (x * (2.43 * x + 0.59) + 0.14);
    col = pow(clamp(lin, 0.0, 1.0), vec3(1.0 / 2.2));

    // Gentle vibrance + saturation curve without clipping highlights
    float maxC = max(col.r, max(col.g, col.b));
    float minC = min(col.r, min(col.g, col.b));
    float satVal = maxC - minC;
    float lum = dot(col, vec3(0.299, 0.587, 0.114));
    float vibSat = uSaturation * (1.0 + (1.0 - satVal) * 0.12);
    col = mix(vec3(lum), col, vibSat);

    // Contrast around midpoint
    col = (col - 0.5) * uContrast + 0.5;

    // Vignette
    if (uVignetteEnabled == 1) {
        vec2 centered = vTexCoord - vec2(0.5);
        float dist = dot(centered, centered);
        float vig = 1.0 - smoothstep(0.18, 0.72, dist) * uVignetteIntensity;
        col *= vig;
    }

    // Gamma adjustment
    col = clamp(col, 0.0, 1.0);
    if (abs(uGamma - 1.0) > 0.01) {
        col = pow(col, vec3(1.0 / max(uGamma, 0.4)));
    }

    // Final 8-bit ordered dither prevents sky/fog gradient banding on weak GPUs
    col += (bayer4x4(gl_FragCoord.xy) - 0.5) / 255.0;

    gl_FragColor = vec4(clamp(col, 0.0, 1.0), src.a);
}
