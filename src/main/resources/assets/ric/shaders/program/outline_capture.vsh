#version 150 compatibility

// RenderType.outline's Position/UV0 inputs mapped to MITE's native Tessellator arrays.
out vec2 texCoord0;

void main() {
    gl_Position = gl_ModelViewProjectionMatrix * gl_Vertex;
    texCoord0 = gl_MultiTexCoord0.xy;
}
