#version 120

varying vec3 vWorldDir;

void main() {
    vWorldDir = gl_Vertex.xyz;
    gl_Position = gl_ModelViewProjectionMatrix * gl_Vertex;
}
