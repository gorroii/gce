package org.gradezk.gce.Utils;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import org.gradezk.gce.AttachmentData.ClothesDataComponents;
import org.gradezk.gce.AttachmentData.GCEClothesSlot;
import org.gradezk.gce.AttachmentData.IEditor;
import org.gradezk.gce.AttachmentData.PlayerClothingData;
import org.gradezk.gce.AttachmentData.TattooLayer;
import org.gradezk.gce.Init.Item.ClothItem;
import org.gradezk.gce.gcemod;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.InputStream;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class SkinUtils {

    private static final Logger LOGGER = LogUtils.getLogger();

    // UUID -> composed skin ResourceLocation
    private static final Map<UUID, ResourceLocation> skinCache = new ConcurrentHashMap<>();

    // Track which textures are currently being built to avoid race conditions
    private static final Set<UUID> buildingSkins = ConcurrentHashMap.newKeySet();

    // Track which dynamic textures we have actually registered
    private static final Set<ResourceLocation> registeredTextures = ConcurrentHashMap.newKeySet();

    // Draw order - bottom layer first, top layer last
    private static final GCEClothesSlot[] DRAW_ORDER = {
            GCEClothesSlot.PANTIES,
            GCEClothesSlot.BRA,
            GCEClothesSlot.SHIRT,
            GCEClothesSlot.PANTS,
            GCEClothesSlot.GLOVES,
            GCEClothesSlot.BELT,
            GCEClothesSlot.JACKET,
            GCEClothesSlot.SHOES,
            GCEClothesSlot.HEAD
    };

    // =====================================================================
    //  PUBLIC API
    // =====================================================================

    public static ResourceLocation getOrCreateSkin(UUID uuid) {
        Minecraft mc = Minecraft.getInstance();

        if (mc.level == null) return getFallbackSkin(uuid);

        // Return cached version if available and ready
        if (skinCache.containsKey(uuid)) {
            ResourceLocation cached = skinCache.get(uuid);
            // Verify the texture is actually loaded
            if (mc.getTextureManager().getTexture(cached, null) != null) {
                return cached;
            } else {
                // Cache is invalid, remove it
                skinCache.remove(uuid);
            }
        }

        Player player = mc.level.getPlayerByUUID(uuid);
        if (player == null) return getFallbackSkin(uuid);

        // Check if skin is already being built
        if (buildingSkins.contains(uuid)) {
            return getFallbackSkin(uuid);
        }

        return buildSkin(uuid, player, mc);
    }

    public static void invalidateCache(UUID uuid) {
        ResourceLocation dynLoc = getDynamicLocation(uuid);
        Minecraft mc = Minecraft.getInstance();
        if (mc != null) {
            safeRelease(mc.getTextureManager(), dynLoc);
        }
        skinCache.remove(uuid);
        buildingSkins.remove(uuid);
    }

    public static void invalidateCache(Player player) {
        invalidateCache(player.getUUID());
    }

    private static ResourceLocation getFallbackSkin(UUID uuid) {
        // Return a safe fallback texture
        return ResourceLocation.fromNamespaceAndPath(gcemod.MODID, "textures/entity/player/skin/male.png");
    }

    // =====================================================================
    //  PRIVATE - BUILD
    // =====================================================================

    private static ResourceLocation buildSkin(UUID uuid, Player player, Minecraft mc) {
        // Mark that we're building this skin
        if (!buildingSkins.add(uuid)) {
            return getFallbackSkin(uuid);
        }

        try {
            IEditor editor = player.getData(ClothesDataComponents.PLAYER_EDITOR.get());
            String gender = editor.getGender();

            ResourceLocation baseSkinLoc = ResourceLocation.fromNamespaceAndPath(
                    gcemod.MODID,
                    "textures/entity/player/skin/" + gender + ".png"
            );

            ResourceLocation outputLoc = getDynamicLocation(uuid);
            TextureManager tm = mc.getTextureManager();

            // Safe release of old texture
            safeRelease(tm, outputLoc);

            // 1. Load base skin
            NativeImage skin = loadImage(mc, baseSkinLoc);
            if (skin == null) {
                LOGGER.warn("Base skin texture not found: {}", baseSkinLoc);
                return getFallbackSkin(uuid);
            }

            // 2. Apply skin color tint
            applyColorTint(skin, editor.getSkinColor());

            // 3. Eye whites (gender specific)
            ResourceLocation eyeWhitesLoc = ResourceLocation.fromNamespaceAndPath(
                    gcemod.MODID,
                    "textures/entity/player/skin/eyes_white" + (editor.isFemale() ? "_female" : "") + ".png"
            );
            applyOverlay(skin, mc, eyeWhitesLoc);

            // 4. Eye color
            ResourceLocation eyeBaseLoc = ResourceLocation.fromNamespaceAndPath(
                    gcemod.MODID,
                    "textures/entity/player/skin/eyes_base.png"
            );
            NativeImage eyes = loadImage(mc, eyeBaseLoc);
            if (eyes != null) {
                applyColorTint(eyes, editor.getEyeColor());
                applyOverlayNative(skin, eyes);
            }

            // 5. Tattoo layers (under hair & clothes, first in list = bottom-most)
            applyTattooLayers(skin, mc, editor);

            // 6. Hair layers
            applyHairLayers(skin, mc, editor);

            // 7. Clothing in draw order
            applyClothingLayers(skin, mc, player, gender);

            // 7. Register final texture - MUST be done on render thread
            DynamicTexture dynTex = new DynamicTexture(skin);

            // Ensure the texture is ready before registering
            dynTex.load(mc.getResourceManager());
            tm.register(outputLoc, dynTex);

            // Force the texture to be loaded immediately
            tm.getTexture(outputLoc);

            registeredTextures.add(outputLoc);
            skinCache.put(uuid, outputLoc);

            LOGGER.debug("Built and registered skin for {}", uuid);
            return outputLoc;

        } catch (Exception e) {
            LOGGER.error("Failed to build skin for {}: {}", uuid, e.getMessage(), e);
            return getFallbackSkin(uuid);
        } finally {
            buildingSkins.remove(uuid);
        }
    }

    private static ResourceLocation getDynamicLocation(UUID uuid) {
        return ResourceLocation.fromNamespaceAndPath(
                gcemod.MODID,
                "dynamic/skin_" + uuid.toString().replace("-", "")
        );
    }

    // =====================================================================
    //  PRIVATE - TATTOOS
    // =====================================================================

    private static void applyTattooLayers(NativeImage skin, Minecraft mc, IEditor editor) {
        for (TattooLayer layer : editor.getTattoos()) {
            ResourceLocation loc = ResourceLocation.fromNamespaceAndPath(
                    gcemod.MODID,
                    "textures/entity/player/tattoo/" + layer.id() + ".png"
            );
            NativeImage tattoo = loadImage(mc, loc);
            if (tattoo == null) {
                LOGGER.debug("Tattoo texture not found: {}", loc);
                continue;
            }
            if ((layer.color() & 0xFFFFFF) != TattooLayer.DEFAULT_COLOR) {
                applyColorTint(tattoo, layer.color());
            }
            applyOverlayNative(skin, tattoo);
        }
    }

    // =====================================================================
    //  PRIVATE - HAIR
    // =====================================================================

    private static void applyHairLayers(NativeImage skin, Minecraft mc, IEditor editor) {
        int hairId       = editor.getHair();
        int facialHairId = editor.getFacialHair();
        int hairColor    = editor.getHairColor();

        ResourceLocation facialLoc = ResourceLocation.fromNamespaceAndPath(
                gcemod.MODID,
                "textures/entity/player/hair/facial/" + facialHairId + ".png"
        );
        ResourceLocation hairLoc = ResourceLocation.fromNamespaceAndPath(
                gcemod.MODID,
                "textures/entity/player/hair/" + hairId + ".png"
        );

        NativeImage facialHair = loadImage(mc, facialLoc);
        NativeImage hair       = loadImage(mc, hairLoc);

        if (facialHair == null && hair == null) return;

        if (facialHair == null) {
            applyColorTint(hair, hairColor);
            applyOverlayNative(skin, hair);
            return;
        }

        if (hair == null) {
            applyColorTint(facialHair, hairColor);
            applyOverlayNative(skin, facialHair);
            return;
        }

        // Stamp hair on top of beard (hard replace, no blend)
        stampOnTop(facialHair, hair);
        hair.close();

        // Tint merged result
        applyColorTint(facialHair, hairColor);

        // Overlay onto skin
        applyOverlayNative(skin, facialHair);
    }

    private static void stampOnTop(NativeImage base, NativeImage overlay) {
        int width  = Math.min(base.getWidth(),  overlay.getWidth());
        int height = Math.min(base.getHeight(), overlay.getHeight());

        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                int pixel = overlay.getPixelRGBA(x, y);
                int alpha = (pixel >> 24) & 0xFF;
                if (alpha == 0) continue;
                base.setPixelRGBA(x, y, pixel);
            }
        }
    }

    // =====================================================================
    //  PRIVATE - CLOTHING
    // =====================================================================

    private static void applyClothingLayers(NativeImage skin, Minecraft mc, Player player, String gender) {
        PlayerClothingData clothing = player.getData(ClothesDataComponents.PLAYER_CLOTHING.get());

        for (GCEClothesSlot slot : DRAW_ORDER) {
            var stack = clothing.getSlot(slot);
            if (stack.isEmpty()) continue;
            if (!(stack.getItem() instanceof ClothItem clothItem)) continue;

            ResourceLocation overlayLoc = clothItem.getTexture(gender);
            if (overlayLoc == null) continue;

            LOGGER.debug("Applying clothing layer: {} -> {}", slot.getSerializedName(), overlayLoc);
            applyOverlay(skin, mc, overlayLoc);
        }
    }

    // =====================================================================
    //  PRIVATE - PIXEL OPS
    // =====================================================================

    public static void applyColorTint(NativeImage image, int color) {
        int rTint = (color >> 16) & 0xFF;
        int gTint = (color >> 8)  & 0xFF;
        int bTint =  color        & 0xFF;

        float rF = rTint / 255f;
        float gF = gTint / 255f;
        float bF = bTint / 255f;

        int width  = image.getWidth();
        int height = image.getHeight();

        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                int pixel = image.getPixelRGBA(x, y);
                int a = (pixel >> 24) & 0xFF;
                if (a == 0) continue;

                int b = (pixel >> 16) & 0xFF;
                int g = (pixel >> 8)  & 0xFF;
                int r =  pixel        & 0xFF;

                int rOut = Math.min(255, (int)(r * rF));
                int gOut = Math.min(255, (int)(g * gF));
                int bOut = Math.min(255, (int)(b * bF));

                image.setPixelRGBA(x, y, (a << 24) | (bOut << 16) | (gOut << 8) | rOut);
            }
        }
    }

    private static void applyOverlayNative(NativeImage base, NativeImage overlay) {
        int width  = Math.min(base.getWidth(),  overlay.getWidth());
        int height = Math.min(base.getHeight(), overlay.getHeight());

        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                int op = overlay.getPixelRGBA(x, y);
                int aO = (op >> 24) & 0xFF;
                if (aO == 0) continue;

                int bp = base.getPixelRGBA(x, y);

                int bO = (op >> 16) & 0xFF;
                int gO = (op >> 8)  & 0xFF;
                int rO =  op        & 0xFF;

                int aB = (bp >> 24) & 0xFF;
                int bB = (bp >> 16) & 0xFF;
                int gB = (bp >> 8)  & 0xFF;
                int rB =  bp        & 0xFF;

                float alphaO = aO / 255f;
                float alphaB = aB / 255f;
                float outA   = alphaO + alphaB * (1 - alphaO);

                if (outA == 0) continue;

                int rOut = (int)((rO * alphaO + rB * alphaB * (1 - alphaO)) / outA);
                int gOut = (int)((gO * alphaO + gB * alphaB * (1 - alphaO)) / outA);
                int bOut = (int)((bO * alphaO + bB * alphaB * (1 - alphaO)) / outA);

                base.setPixelRGBA(x, y,
                        ((int)(outA * 255) << 24) | (bOut << 16) | (gOut << 8) | rOut
                );
            }
        }
        overlay.close();
    }

    private static void applyOverlay(NativeImage base, Minecraft mc, ResourceLocation loc) {
        NativeImage overlay = loadImage(mc, loc);
        if (overlay == null) return;
        applyOverlayNative(base, overlay);
    }

    // =====================================================================
    //  PRIVATE - UTILS
    // =====================================================================

    private static NativeImage loadImage(Minecraft mc, ResourceLocation loc) {
        try {
            var resource = mc.getResourceManager().getResource(loc);
            if (resource.isEmpty()) return null;
            try (InputStream input = resource.get().open()) {
                return NativeImage.read(input);
            }
        } catch (IOException e) {
            LOGGER.debug("Could not load image {}: {}", loc, e.getMessage());
            return null;
        }
    }

    /**
     * Only release if we actually registered it - no more FileNotFoundException spam
     */
    private static void safeRelease(TextureManager tm, ResourceLocation loc) {
        if (registeredTextures.contains(loc)) {
            tm.release(loc);
            registeredTextures.remove(loc);
        }
    }
}