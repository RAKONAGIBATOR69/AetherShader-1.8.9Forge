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
    vec3 skyZenith = mix(vec3(0.04, 0.08, 0.17), vec3(0.24, 0.48, 0.84), uDayFactor);
    vec3 skyHorizon = mix(vec3(0.08, 0.13, 0.24), uFogColor, 0.88);
    vec3 envRefl = mix(skyHorizon, skyZenith, clamp(reflDir.y * 1.25, 0.0, 1.0));

    // Specular sun/moon sparkle
    vec3 activeLight = normalize(uSunDir.y >= -0.05 ? uSunDir : -uSunDir);
    vec3 halfVec = normalize(activeLight + viewDir);
    float spec = pow(max(dot(normal, halfVec), 0.0), 64.0);
    vec3 specCol = mix(vec3(0.65, 0.78, 1.0), vec3(1.0, 0.88, 0.72), uDayFactor);

    vec3 waterBase = vBiomeTint * mix(vec3(0.06, 0.13, 0.22), vec3(0.14, 0.36, 0.50), uDayFactor);
    vec3 color = waterBase;
    if (uEnableReflection == 1) {
        color = mix(waterBase, envRefl, clamp(fresnel * 0.82 + 0.12, 0.0, 0.90));
    } else {
        color = mix(waterBase, skyHorizon, fresnel * 0.42);
    }
    color += specCol * spec * mix(0.28, 0.65, uDayFactor);

    float dist = length(vLocalPos);
    float distFade = 1.0 - smoothstep(42.0, 90.0, dist);
    float alpha = clamp((0.22 + fresnel * 0.46 + spec * 0.30) * distFade, 0.0, 0.82);
    gl_FragColor = vec4(color, alpha);
}
