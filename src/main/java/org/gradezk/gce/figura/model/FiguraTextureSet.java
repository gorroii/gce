package org.gradezk.gce.figura.model;

/**
 * A logical texture group (base + optional emissive/normal/specular maps).
 * Each model part references one of these by index.
 */
public final class FiguraTextureSet {

    private final String baseName;
    private FiguraTexture primary;
    private FiguraTexture emissive;
    private FiguraTexture normal;
    private FiguraTexture specular;

    public FiguraTextureSet(String baseName) {
        this.baseName = baseName;
    }

    public String getBaseName() {
        return baseName;
    }

    public FiguraTexture getPrimary() {
        return primary;
    }

    /** True when the primary texture needs alpha blending instead of cutout. */
    public boolean isSemiTransparent() {
        return primary != null && primary.isSemiTransparent();
    }

    public void setPrimary(FiguraTexture primary) {
        this.primary = primary;
    }

    public FiguraTexture getEmissive() {
        return emissive;
    }

    public void setEmissive(FiguraTexture emissive) {
        this.emissive = emissive;
    }

    public FiguraTexture getNormal() {
        return normal;
    }

    public void setNormal(FiguraTexture normal) {
        this.normal = normal;
    }

    public FiguraTexture getSpecular() {
        return specular;
    }

    public void setSpecular(FiguraTexture specular) {
        this.specular = specular;
    }
}
