#version 120

uniform sampler2D uTexture;
uniform float uDayFactor;

varying vec2 vTexCoord;
varying vec3 vColor;

void main() {
    vec4 tex = texture2D(uTexture, vTexCoord);
    if (tex.a < 0.5) {
        discard;
    }
    vec3 lit = tex.rgb * vColor * mix(0.32, 1.0, uDayFactor);
    gl_FragColor = vec4(lit, 1.0);
}
