#version 150

uniform sampler2D Sampler0;
uniform vec4 ColorModulator;
uniform int UseTexture;
in vec2 texCoord0;
out vec4 fragColor;

void main() {
    if (UseTexture != 0 && texture(Sampler0, texCoord0).a == 0.0) discard;
    fragColor = ColorModulator;
}
