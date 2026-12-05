package org.gradezk.gce.figura.model;

import net.minecraft.resources.ResourceLocation;

/** A texture loaded from a Figura avatar, ready to be bound by a RenderType. */
public final class FiguraTexture {

    private final String name;
    private final ResourceLocation location;
    private final int width;
    private final int height;

    public FiguraTexture(String name, ResourceLocation location, int width, int height) {
        this.name = name;
        this.location = location;
        this.width = width;
        this.height = height;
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
