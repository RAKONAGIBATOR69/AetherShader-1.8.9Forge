#version 120

uniform sampler2D uScene;
varying vec2 vTexCoord;

void main() {
    gl_FragColor = texture2D(uScene, vTexCoord);
}
