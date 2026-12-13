#version 120

uniform vec3 uSunDir;
uniform vec3 uFogColor;
uniform float uTime;
uniform float uWaveStrength;
uniform float uDayFactor;
uniform int uEnableReflection;

varying vec3 vWorldPos;
varying vec3 vLocalPos;
varying vec3 vBiomeTint;

void main() {
    vec2 uv = vWorldPos.xz;
    float t = uTime;

    // Dual-wave normal ripples for crisp water facets
    float w1 = sin(uv.x * 2.9 + t * 2.3 + cos(uv.y * 1.7 - t * 1.1));
    float w2 = cos(uv.y * 3.4 - t * 2.0 + sin(uv.x * 2.1 + t * 1.4));
    float nx = (w1 * 0.14 + w2 * 0.09) * uWaveStrength;
    float nz = (w2 * 0.14 - w1 * 0.09) * uWaveStrength;
    vec3 normal = normalize(vec3(nx, 1.0, nz));

    vec3 viewDir = normalize(-vLocalPos);
    float ndotv = clamp(dot(normal, viewDir), 0.05, 1.0);
    float fresnel = pow(1.0 - ndotv, 3.1);

    vec3 reflDir = reflect(-viewDir, normal);
    vec3 skyZenith = mix(vec3(0.04, 0.08, 0.18), vec3(0.20, 0.50, 0.92), uDayFactor);
    vec3 skyHorizon = mix(vec3(0.10, 0.15, 0.26), uFogColor, 0.78);
    vec3 envRefl = mix(skyHorizon, skyZenith, clamp(reflDir.y, 0.0, 1.0));

    // Specular sun/moon sparkle
    vec3 activeLight = normalize(uSunDir.y >= -0.05 ? uSunDir : -uSunDir);
    vec3 halfVec = normalize(activeLight + viewDir);
    float spec = pow(max(dot(normal, halfVec), 0.0), 56.0);
    vec3 specCol = mix(vec3(0.65, 0.78, 1.0), vec3(1.0, 0.94, 0.80), uDayFactor);

    vec3 waterBase = vBiomeTint * mix(vec3(0.08, 0.18, 0.30), vec3(0.18, 0.56, 0.78), uDayFactor);
    vec3 color = waterBase;
    if (uEnableReflection == 1) {
        color = mix(waterBase, envRefl, clamp(fresnel * 0.78 + 0.08, 0.0, 0.88));
    } else {
        color = mix(waterBase, skyHorizon, fresnel * 0.38);
    }
    color += specCol * spec * mix(0.32, 0.75, uDayFactor);

    float dist = length(vLocalPos);
    float distFade = 1.0 - smoothstep(42.0, 90.0, dist);
    float alpha = clamp((0.25 + fresnel * 0.40 + spec * 0.32) * distFade, 0.0, 0.80);
    gl_FragColor = vec4(color, alpha);
}
