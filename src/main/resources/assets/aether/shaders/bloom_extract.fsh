#version 120

uniform sampler2D uScene;
uniform float uThreshold;

varying vec2 vTexCoord;

void main() {
    vec3 col = texture2D(uScene, vTexCoord).rgb;
    float lum = dot(col, vec3(0.2126, 0.7152, 0.0722));
    float weight = smoothstep(uThreshold, uThreshold + 0.28, lum);
    gl_FragColor = vec4(col * weight, 1.0);
}
