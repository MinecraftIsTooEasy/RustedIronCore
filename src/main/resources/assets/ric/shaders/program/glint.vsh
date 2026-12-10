#version 150 compatibility

uniform mat4 TextureMat;
out float vertexDistance;
out vec2 texCoord0;

void main() {
    gl_Position = gl_ModelViewProjectionMatrix * gl_Vertex;
    // MITE keeps its camera/model transforms in the compatibility matrix stack.
    vertexDistance = length((gl_ModelViewMatrix * gl_Vertex).xyz);
    texCoord0 = (TextureMat * vec4(gl_MultiTexCoord0.xy, 0.0, 1.0)).xy;
}
