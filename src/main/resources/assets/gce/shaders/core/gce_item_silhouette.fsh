#version 150

uniform sampler2D Sampler0;

in vec2 texCoord0;

out vec4 fragColor;

void main() {
    // Write an opaque white mask wherever the item's sprite has pixels. Everything else
    // (the transparent parts of the sprite) is left as-is (transparent black).
    vec4 color = texture(Sampler0, texCoord0);
    if (color.a < 0.1) {
        discard;
    }
    fragColor = vec4(1.0, 1.0, 1.0, 1.0);
}
