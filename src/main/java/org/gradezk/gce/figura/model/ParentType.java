package org.gradezk.gce.figura.model;

import org.joml.Vector3f;

/**
 * Maps a Blockbench group name to a vanilla player model part. The offsets are
 * copied from Figura's {@code ParentType} and are used to compensate for the
 * vanilla pivots.
 */
public enum ParentType {
    None(false, 0, 0, 0, "NONE", "Model", "MODEL"),

    Head(true, 0, 0, 0, "HEAD"),
    Body(true, 0, 0, 0, "BODY"),
    LeftArm(true, 5, 2, 0, "LEFT_ARM"),
    RightArm(true, -5, 2, 0, "RIGHT_ARM"),

    // Pivots are kept so accessories attached to them line up. They do not
    // receive vanilla transforms themselves.
    LeftLeggingPivot(false, 0, 0, 0, "LEFT_LEGGING_PIVOT", "LeftLeggingPivot"),
    RightLeggingPivot(false, 0, 0, 0, "RIGHT_LEGGING_PIVOT", "RightLeggingPivot"),

    LeftLeg(true, 1.9f, 12, 0, "LEFT_LEG"),
    RightLeg(true, -1.9f, 12, 0, "RIGHT_LEG"),

    LeftElytraPivot(false, 0, 0, 0, "LEFT_ELYTRA_PIVOT", "LeftElytraPivot", "LeftWingPivot", "LEFT_WING_PIVOT"),
    RightElytraPivot(false, 0, 0, 0, "RIGHT_ELYTRA_PIVOT", "RightElytraPivot", "RightWingPivot", "RIGHT_WING_PIVOT"),

    Cape(false, 0, 0, 0, "CAPE"),
    World(false, 0, 0, 0, "WORLD"),
    Camera(false, 0, 0, 0, "CAMERA", "Billboard", "BILLBOARD"),
    Item(false, 0, 0, 0, "ITEM"),

    LeftItemPivot(false, 0, 0, 0, "LEFT_ITEM_PIVOT"),
    RightItemPivot(false, 0, 0, 0, "RIGHT_ITEM_PIVOT"),
    LeftSpyglassPivot(false, 0, 0, 0, "LEFT_SPYGLASS_PIVOT"),
    RightSpyglassPivot(false, 0, 0, 0, "RIGHT_SPYGLASS_PIVOT"),
    LeftParrotPivot(false, 0, 0, 0, "LEFT_PARROT_PIVOT"),
    RightParrotPivot(false, 0, 0, 0, "RIGHT_PARROT_PIVOT"),

    HelmetItemPivot(false, 0, 0, 0, "HELMET_ITEM_PIVOT"),
    HelmetPivot(false, 0, 0, 0, "HELMET_PIVOT", "HelmetPivot"),
    ChestplatePivot(false, 0, 0, 0, "CHESTPLATE_PIVOT", "ChestplatePivot"),
    LeftShoulderPivot(false, 0, 0, 0, "LEFT_SHOULDER_PIVOT", "LeftShoulderPivot"),
    RightShoulderPivot(false, 0, 0, 0, "RIGHT_SHOULDER_PIVOT", "RightShoulderPivot"),
    LeggingsPivot(false, 0, 0, 0, "LEGGINGS_PIVOT", "LeggingsPivot", "BeltPivot", "BELT_PIVOT"),
    LeftBootPivot(false, 0, 0, 0, "LEFT_BOOT_PIVOT", "LeftBootPivot"),
    RightBootPivot(false, 0, 0, 0, "RIGHT_BOOT_PIVOT", "RightBootPivot");

    public final boolean hasVanillaPart;
    public final float offsetX, offsetY, offsetZ;
    public final String[] aliases;

    ParentType(boolean hasVanillaPart, float x, float y, float z, String... aliases) {
        this.hasVanillaPart = hasVanillaPart;
        this.offsetX = x;
        this.offsetY = y;
        this.offsetZ = z;
        this.aliases = aliases;
    }

    public static ParentType get(String name) {
        if (name == null || name.isEmpty()) {
            return None;
        }
        String lower = name.toLowerCase();
        for (ParentType type : values()) {
            if (lower.startsWith(type.name().toLowerCase())) {
                return type;
            }
            for (String alias : type.aliases) {
                if (lower.startsWith(alias.toLowerCase())) {
                    return type;
                }
            }
        }
        return None;
    }
}
