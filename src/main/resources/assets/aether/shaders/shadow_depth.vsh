#version 120

uniform mat4 uLightViewProj;

void main() {
    gl_Position = uLightViewProj * gl_Vertex;
}
