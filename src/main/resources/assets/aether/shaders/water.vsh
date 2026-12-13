#version 120

uniform vec3 uCameraPos;
uniform float uTime;
uniform float uWaveStrength;

varying vec3 vWorldPos;
varying vec3 vLocalPos;
varying vec3 vBiomeTint;

void main() {
    vBiomeTint = gl_Color.rgb;
    vec3 pos = gl_Vertex.xyz;
    vec3 wPos = uCameraPos + pos;

    // Subtle vertex ripple that stays below 0.045 blocks so block edges never clip awkwardly
    float wave = sin(wPos.x * 1.6 + uTime * 2.2) * cos(wPos.z * 1.4 - uTime * 1.7);
    pos.y += wave * 0.028 * uWaveStrength;

    vLocalPos = pos;
    vWorldPos = uCameraPos + pos;
    gl_Position = gl_ModelViewProjectionMatrix * vec4(pos, 1.0);
}
