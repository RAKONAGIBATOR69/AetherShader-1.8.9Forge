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

void main() {
    vec4 src = texture2D(uScene, vTexCoord);
    vec3 col = src.rgb;

    if (uBloomEnabled == 1) {
        vec3 bloom = texture2D(uBloom, vTexCoord).rgb;
        col += bloom * uBloomIntensity;
    }

    // Lightweight ACES-inspired soft shoulder tone mapping for LDR/HDR parity
    vec3 x = max(col, vec3(0.0));
    col = (x * (2.25 * x + 0.10)) / (x * (2.15 * x + 0.58) + 0.06);

    // Saturation
    float lum = dot(col, vec3(0.299, 0.587, 0.114));
    col = mix(vec3(lum), col, uSaturation);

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

    gl_FragColor = vec4(col, src.a);
}
