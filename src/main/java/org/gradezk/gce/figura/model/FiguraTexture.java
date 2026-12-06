package org.gradezk.gce.figura.model;

import net.minecraft.resources.ResourceLocation;

/** A texture loaded from a Figura avatar, ready to be bound by a RenderType. */
public final class FiguraTexture {

    private final String name;
    private final ResourceLocation location;
    private final int width;
    private final int height;
    private final boolean semiTransparent;

    public FiguraTexture(String name, ResourceLocation location, int width, int height,
                         boolean semiTransparent) {
        this.name = name;
        this.location = location;
        this.width = width;
        this.height = height;
        this.semiTransparent = semiTransparent;
    }

    /**
     * True when the texture contains pixels that are neither fully opaque nor
     * fully transparent. Those need blending; all other textures can use the
     * cheaper cutout pass, which also avoids layer-sorting artefacts.
     */
    public boolean isSemiTransparent() {
        return semiTransparent;
    }

    public String getName() {
        return name;
    }

    public ResourceLocation getLocation() {
        return location;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }
}
