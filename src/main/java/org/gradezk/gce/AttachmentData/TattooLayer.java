package org.gradezk.gce.AttachmentData;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * A single tattoo layer applied on top of the skin, in the same style as the
 * clothing/hair overlay system. The id references
 * {@code textures/entity/player/tattoo/<id>.png} and the color tints the ink
 * (0xFFFFFF = no tint). Layers are drawn in list order, first = bottom-most.
 */
public record TattooLayer(int id, int color) {

    public static final int DEFAULT_COLOR = 0xFFFFFF;

    public static final Codec<TattooLayer> CODEC = RecordCodecBuilder.create(instance ->
            instance.group(
                    Codec.INT.fieldOf("id").forGetter(TattooLayer::id),
                    Codec.INT.fieldOf("color").forGetter(TattooLayer::color)
            ).apply(instance, TattooLayer::new)
    );

    public TattooLayer(int id) {
        this(id, DEFAULT_COLOR);
    }
}
