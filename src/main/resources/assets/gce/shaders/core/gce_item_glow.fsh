#version 150

uniform sampler2D Sampler0;

uniform vec4 ColorModulator;
uniform vec2 InSize;

in vec2 texCoord0;

out vec4 fragColor;

void main() {
    // sharp = silhouette alpha at the exact pixel (1 inside the item, 0 outside).
    float sharp = texture(Sampler0, texCoord0).a;
    if (sharp > 0.95) {
        // Inside the item's sprite: never tint the item itself, only the halo around it.
        discard;
    }

    // 7x7 box blur of the silhouette. Outside the sprite the blurred alpha is high in the
    // ring around the item and falls off away from it, which produces the soft glow.
    vec2 pixel = 1.0 / InSize;
    float blur = 0.0;
    for (int x = -3; x <= 3; x++) {
        for (int y = -3; y <= 3; y++) {
            blur += texture(Sampler0, texCoord0 + vec2(float(x), float(y)) * pixel).a;
        }
    }
    blur /= 49.0;

    // A bright core hugging the silhouette that fades outwards: 2.5x boost, then ramp down
    // as the blur spreads. (1 - sharp) removes the interior of the item.
    float glow = clamp(blur * 2.5 * (1.0 - sharp), 0.0, 1.0);
    if (glow < 0.01) {
        discard;
    }
    fragColor = vec4(ColorModulator.rgb, ColorModulator.a * glow);
}
