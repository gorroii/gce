package org.gradezk.gce.Utils;

import net.minecraft.resources.ResourceLocation;
import org.gradezk.gce.gcemod;

/**
 * Every player-composite texture path in one place.
 * <p>
 * The skin pipeline ({@code SkinUtils}) and the editor tabs both need to know
 * where the base skin, eyes, hair, tattoos and clothing live. Keeping the
 * strings here means a folder rename only touches one file.
 */
public final class GceTextures {

    private static final String PLAYER = "textures/entity/player/";

    private GceTextures() {
    }

    public static ResourceLocation skin(String gender) {
        return gce(PLAYER + "skin/" + gender + ".png");
    }

    public static ResourceLocation eyesBase() {
        return gce(PLAYER + "skin/eyes_base.png");
    }

    public static ResourceLocation eyeWhites(boolean female) {
        return gce(PLAYER + "skin/eyes_white" + (female ? "_female" : "") + ".png");
    }

    public static ResourceLocation hair(int id) {
        return gce(PLAYER + "hair/" + id + ".png");
    }

    public static ResourceLocation facialHair(int id) {
        return gce(PLAYER + "hair/facial/" + id + ".png");
    }

    public static ResourceLocation tattoo(int id) {
        return gce(PLAYER + "tattoo/" + id + ".png");
    }

    /** Clothing layer texture, resolved from the item's own registry namespace. */
    public static ResourceLocation clothing(ResourceLocation itemId, boolean genderSpecific, String gender) {
        return ResourceLocation.fromNamespaceAndPath(itemId.getNamespace(),
                PLAYER + "clothes/" + (genderSpecific ? gender + "/" : "") + itemId.getPath() + ".png");
    }

    public static ResourceLocation missingClothing() {
        return gce(PLAYER + "clothes/missing.png");
    }

    private static ResourceLocation gce(String path) {
        return ResourceLocation.fromNamespaceAndPath(gcemod.MODID, path);
    }
}
