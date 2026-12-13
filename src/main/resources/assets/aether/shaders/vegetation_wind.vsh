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

    // gl_Normal.x encodes foliage amplitude weight (0.04 for leaves, 0.10 for grass/flowers)
    // gl_Normal.y encodes top-vertex mask (0 = anchored bottom, 1 = swaying tip)
    float amp = gl_Normal.x * uWindStrength;
    float weight = gl_Normal.y;
    float freq = gl_Normal.z;

    float phase = wPos.x * 0.73 + wPos.z * 0.61 + wPos.y * 0.37;
    float t = uTime * uWindSpeed * freq;

    float swayX = (sin(t + phase) * 0.7 + sin(t * 2.13 + phase * 1.7) * 0.3) * amp * weight;
    float swayZ = (cos(t * 0.89 + phase * 1.3) * 0.65) * amp * weight;

    pos.x += swayX;
    pos.z += swayZ;

    gl_Position = gl_ModelViewProjectionMatrix * vec4(pos, 1.0);
}
