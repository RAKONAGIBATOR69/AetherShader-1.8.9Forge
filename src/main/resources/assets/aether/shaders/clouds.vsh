#version 120

uniform vec3 uCameraPos;
varying vec3 vWorldPos;
varying vec3 vLocalPos;

void main() {
    vLocalPos = gl_Vertex.xyz;
    vWorldPos = uCameraPos + gl_Vertex.xyz;
    gl_Position = gl_ModelViewProjectionMatrix * gl_Vertex;
}
