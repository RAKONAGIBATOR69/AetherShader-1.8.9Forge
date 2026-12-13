#version 120

uniform vec3 uCameraPos;
uniform float uTime;
uniform float uWindStrength;
uniform float uWindSpeed;

varying vec2 vTexCoord;
varying vec3 vColor;

void main() {
    vTexCoord = gl_MultiTexCoord0.xy;
    vColor = gl_Color.rgb;

    vec3 pos = gl_Vertex.xyz;
    vec3 wPos = uCameraPos + pos;

    // gl_Normal.x encodes foliage amplitude weight (0.045 for leaves, 0.11 for grass/flowers)
    // gl_Normal.y encodes top-vertex mask (0 = anchored bottom, 1 = swaying tip)
    float amp = gl_Normal.x * uWindStrength;
    float weight = gl_Normal.y;
    float freq = gl_Normal.z;

    float phase = wPos.x * 0.78 + wPos.z * 0.64 + wPos.y * 0.42;
    float t = uTime * uWindSpeed * freq;
    // Traveling meadow/forest gust envelope
    float gust = 0.72 + 0.55 * sin(wPos.x * 0.16 + wPos.z * 0.12 - uTime * uWindSpeed * 0.95);

    float swayX = (sin(t + phase) * 0.74 + sin(t * 2.27 + phase * 1.65) * 0.34) * amp * weight * gust;
    float swayY = sin(t * 1.55 + phase * 1.15) * amp * 0.32 * weight * gust;
    float swayZ = (cos(t * 0.94 + phase * 1.28) * 0.72 + cos(t * 1.95 - phase) * 0.24) * amp * weight * gust;

    pos.x += swayX;
    pos.y += swayY;
    pos.z += swayZ;

    gl_Position = gl_ModelViewProjectionMatrix * vec4(pos, 1.0);
}
