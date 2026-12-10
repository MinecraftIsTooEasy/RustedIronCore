#version 150

in vec2 vUv;
in vec4 vColor;
uniform sampler2D map;
uniform int materialType;
out vec4 fragColor;

void main() {
    vec4 tColor = texture(map, vUv);
    if (materialType == 0) {
        if (tColor.a < 0.5) discard;
        tColor.a = 1.0;
    } else if (materialType == 1) {
        tColor.a = 1.0;
    } else {
        tColor.a = tColor.a * vColor.a;
    }
    fragColor = vec4(tColor.rgb * vColor.rgb, tColor.a);
}
