#version 120

uniform sampler2D uSource;
uniform vec2 uDirection;

varying vec2 vTexCoord;

void main() {
    vec3 sum = vec3(0.0);
    sum += texture2D(uSource, clamp(vTexCoord - uDirection * 2.0, 0.001, 0.999)).rgb * 0.12;
    sum += texture2D(uSource, clamp(vTexCoord - uDirection,       0.001, 0.999)).rgb * 0.22;
    sum += texture2D(uSource, vTexCoord).rgb * 0.32;
    sum += texture2D(uSource, clamp(vTexCoord + uDirection,       0.001, 0.999)).rgb * 0.22;
    sum += texture2D(uSource, clamp(vTexCoord + uDirection * 2.0, 0.001, 0.999)).rgb * 0.12;
    gl_FragColor = vec4(sum, 1.0);
}
