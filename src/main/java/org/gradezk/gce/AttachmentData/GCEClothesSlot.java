package org.gradezk.gce.AttachmentData;

import net.minecraft.resources.ResourceLocation;
import org.gradezk.gce.gcemod;

/**
 * Clothing equipment slots. The GUI position and placeholder icon live here so
 * the menu and the screen cannot drift apart.
 */
public enum GCEClothesSlot {
    HEAD("head", 0, 44, 8, "hat"),
    SHIRT("shirt", 1, 44, 26, "shirt"),
    PANTS("pants", 2, 44, 44, "pants"),
    SHOES("shoes", 3, 44, 62, "shoes"),
    BRA("bra", 4, 126, 8, "bra"),
    JACKET("jacket", 5, 126, 26, "jacket"),
    GLOVES("gloves", 6, 144, 26, "gloves"),
    PANTIES("panties", 7, 126, 44, "panties"),
    BELT("belt", 8, 126, 62, "belt");

    private static final String ICON_ROOT = "textures/gui/container/";

    private final String name;
    private final int id;
    private final int guiX;
    private final int guiY;
    private final String iconName;

    GCEClothesSlot(String name, int id, int guiX, int guiY, String iconName) {
        this.name = name;
        this.id = id;
        this.guiX = guiX;
        this.guiY = guiY;
        this.iconName = iconName;
    }

    public String getSerializedName() {
        return this.name;
    }

    public int getId() {
        return id;
    }

    /** X position of the slot inside the clothing GUI, in GUI pixels. */
    public int getGuiX() {
        return guiX;
    }

    /** Y position of the slot inside the clothing GUI, in GUI pixels. */
    public int getGuiY() {
        return guiY;
    }

    /** Placeholder icon drawn while the slot is empty. */
    public ResourceLocation getIcon() {
        return ResourceLocation.fromNamespaceAndPath(gcemod.MODID, ICON_ROOT + iconName + ".png");
    }

    public static GCEClothesSlot getFromID(int id) {
        for (GCEClothesSlot slot : values()) {
            if (slot.id == id) return slot;
        }
        throw new IllegalArgumentException("Invalid clothing slot ID: " + id);
    }

    public boolean isGenderSpecific() {
        return this == SHIRT || this == JACKET || this == GLOVES;
    }
}
