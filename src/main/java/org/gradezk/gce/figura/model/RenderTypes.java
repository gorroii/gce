package org.gradezk.gce.figura.model;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

import java.util.function.Function;

/** Subset of Figura's render types, mapped onto vanilla render types. */
public enum RenderTypes {
    NONE(location -> null),

    CUTOUT(RenderType::entityCutoutNoCull),
    CUTOUT_CULL(RenderType::entityCutout),

    TRANSLUCENT(RenderType::entityTranslucent),
    TRANSLUCENT_CULL(RenderType::entityTranslucentCull),

    EMISSIVE(RenderType::eyes),
    EYES(RenderType::eyes),
    EMISSIVE_SOLID(location -> RenderType.beaconBeam(location, false));

    private final Function<ResourceLocation, RenderType> factory;

    RenderTypes(Function<ResourceLocation, RenderType> factory) {
        this.factory = factory;
    }

    public RenderType get(ResourceLocation location) {
        if (this == NONE || location == null) {
            return null;
        }
        return factory.apply(location);
    }
}
