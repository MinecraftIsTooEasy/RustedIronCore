#version 150 compatibility

out vec2 vUv;
out vec4 vColor;

void main() {
    vColor = gl_Color;
    vUv = gl_MultiTexCoord0.xy;
    gl_Position = gl_ModelViewProjectionMatrix * gl_Vertex;
}
