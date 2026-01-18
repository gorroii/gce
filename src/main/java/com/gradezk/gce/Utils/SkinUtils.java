package com.gradezk.gce.Utils;

import com.gradezk.gce.Common.Caps.Items.Clothes.ClothesStateProvider;
import com.gradezk.gce.Common.Caps.Player.ClothesProvider;
import com.gradezk.gce.Common.Caps.Player.IEditor;
import com.gradezk.gce.Common.Caps.Player.IEditorProvider;
import com.gradezk.gce.Common.Caps.Player.IGenderProvider;
import com.gradezk.gce.GCEMOD;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.IItemHandler;

import java.awt.*;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class SkinUtils {
    private static final Map<UUID, ResourceLocation> cache = new HashMap<>();
    private static final Map<String, ResourceLocation> hairTextureCache = new HashMap<>();
    static ResourceLocation eyesres = new ResourceLocation("gce:textures/entity/player/skin/eyes_base.png");
    static ResourceLocation eyewhitesres = new ResourceLocation("gce:textures/entity/player/skin/eyes_white.png");
     private static final int[] DRAW_ORDER = { 0, 7, 4, 3, 6, 2, 8, 1, 5 };

    /**
     * Get or create a tinted hair texture by hair ID and color
     * @param hairId The hair style ID
     * @param hairColor The color to tint the hair
     * @return ResourceLocation of the tinted hair texture
     */
    public static ResourceLocation getOrCreateHairTexture(int hairId, Color hairColor) {
        Minecraft mc = Minecraft.getInstance();
        String cacheKey =  hairId + "_" + Integer.toHexString(hairColor.getRGB());

        if (hairTextureCache.containsKey(cacheKey)) {
            return hairTextureCache.get(cacheKey);
        }

        ResourceLocation baseHairLoc = new ResourceLocation("gce", "textures/entity/player/hair/"+ hairId + ".png");
        ResourceLocation dynamicLoc = new ResourceLocation("gce", "dynamic/" + cacheKey);

        TextureManager tm = mc.getTextureManager();

        // Clean up old texture if exists
        if (tm.getTexture(dynamicLoc) != null) {
            tm.release(dynamicLoc);
        }

        try {
            var resource = mc.getResourceManager().getResource(baseHairLoc);
            if (resource.isEmpty()) {
                // Hair texture doesn't exist, return a default or null
                return new ResourceLocation("gce", "textures/entity/player/hair/0.png");
            }

            InputStream input = resource.get().open();
            NativeImage hairImage = NativeImage.read(input);
            applyColorTint(hairImage, hairColor.getRed(), hairColor.getGreen(), hairColor.getBlue());

            DynamicTexture dyn = new DynamicTexture(hairImage);
            tm.register(dynamicLoc, dyn);

            hairTextureCache.put(cacheKey, dynamicLoc);
            input.close();
            return dynamicLoc;

        } catch (IOException e) {
            e.printStackTrace();
            return new ResourceLocation("gce", "textures/entity/player/hair/0.png"); // Fallback to default
        }
    }

    public static ResourceLocation getOrCreateSkin(UUID uuid) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.level.getPlayerByUUID(uuid);

        String gender = player.getCapability(IGenderProvider.Gender).map(gendercap -> gendercap.getGender()).orElse(null);

        ResourceLocation skin = new ResourceLocation("gce:textures/entity/player/skin/" + gender+".png");


        if (cache.containsKey(uuid)) {
            return cache.get(uuid);
        }



        if (player == null) {
            return null;
        }
        TextureManager tm = mc.getTextureManager();

        // Compute ResourceLocation
        ResourceLocation loc = new ResourceLocation("gce", "dynamic/skin_" + uuid.toString().replace("-", ""));

        // Delete old texture if exists
        if (tm.getTexture(loc) != null) {
            tm.release(loc);
        }
        try {
            // Load base skin
            NativeImage image = NativeImage.read(mc.getResourceManager()
                    .getResource(skin).orElseThrow().open());
            Color color = new Color(0xD2A679);
            // Getting the player skin color and applying tint to the base skin
            Color skincolor = player.getCapability(IEditorProvider.Editor)
                    .map(skincap -> skincap.getSkincolor())
                    .orElse(color);
            applyColorTint(image, skincolor.getRed(),skincolor.getGreen(),skincolor.getBlue());

            // Eyes white part

                applyOverlay(image,eyewhitesres);


            Color eye = player.getCapability(IEditorProvider.Editor)
                    .map(skincap -> skincap.getEyecolor())
                    .orElse(color);

            NativeImage eyes = NativeImage.read(mc.getResourceManager()
                    .getResource(eyesres).orElseThrow().open());
            applyColorTint(eyes, eye.getRed(),eye.getGreen(),eye.getBlue());



            applyOverlayNative(image, eyes);
            eyes.close();




            Color haircolor = player.getCapability(IEditorProvider.Editor)
                    .map(skincap -> skincap.getHaircolor())
                    .orElse(color);
            int hairId = player.getCapability(IEditorProvider.Editor)
                    .map(skincap -> skincap.getHair())
                    .orElse(0);

            // Apply tinted hair to skin
            ResourceLocation hairLoc = new ResourceLocation("gce", "textures/entity/player/hair/hair" + hairId + ".png");
            var hairResource = mc.getResourceManager().getResource(hairLoc);
            if (hairResource.isPresent()) {
                NativeImage hair = NativeImage.read(hairResource.get().open());
                applyColorTint(hair, haircolor.getRed(), haircolor.getGreen(), haircolor.getBlue());
                applyOverlayNative(image, hair);
                hair.close();
            }









            player.getCapability(ClothesProvider.CLOTHES_INVENTORY).ifPresent(cap -> {
                IItemHandler inv = cap.getInventory();

                // get gender string once


                for (int slot : DRAW_ORDER) {
                    ItemStack stack = inv.getStackInSlot(slot);
                    if (stack.isEmpty()) continue;

                    Integer caps = stack.getCapability(ClothesStateProvider.State)
                            .map(statecap -> statecap.getState())
                            .orElse(null);
                    String capas = (caps != null && caps != 0) ? String.valueOf(caps) : "";

                    // choose path based on slot
                    ResourceLocation overlayLoc;
                    if (slot == 1 || slot == 5 || slot == 6) {
                        overlayLoc = new ResourceLocation(
                                GCEMOD.MOD_ID,
                                "textures/entity/player/clothes/" + gender + "/" +
                                        stack.getItem().getDescriptionId().replace("item.gce.", "") +
                                        capas + ".png"
                        );
                    } else {
                        overlayLoc = new ResourceLocation(
                                GCEMOD.MOD_ID,
                                "textures/entity/player/clothes/" +
                                        stack.getItem().getDescriptionId().replace("item.gce.", "") +
                                        capas + ".png"
                        );
                    }

                    applyOverlay(image, overlayLoc);
                }
            });
            DynamicTexture dyn = new DynamicTexture(image);

            // Register in memory
            tm.register(loc, dyn);


            cache.put(uuid, loc);

            return loc;

        } catch (IOException e) {
            e.printStackTrace();
            return skin;
        }



    }
    public static void ClearCache(Player player) {
        UUID uuid = player.getUUID();
        cache.remove(uuid);

    }

    public static void clearHairTextureCache() {
        Minecraft mc = Minecraft.getInstance();
        TextureManager tm = mc.getTextureManager();

        for (ResourceLocation loc : hairTextureCache.values()) {
            if (tm.getTexture(loc) != null) {
                tm.release(loc);
            }
        }
        hairTextureCache.clear();
    }

    public static void applyColorTint(NativeImage base, int rTint, int gTint, int bTint) {
        int width = base.getWidth();
        int height = base.getHeight();

        float rTintF = rTint / 255f;
        float gTintF = gTint / 255f;
        float bTintF = bTint / 255f;

        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                int pixel = base.getPixelRGBA(x, y);

                int a = (pixel >> 24) & 0xFF;
                if (a == 0) continue; // Skip transparent pixels

                int b = (pixel >> 16) & 0xFF; // Blue
                int g = (pixel >> 8) & 0xFF;  // Green
                int r = pixel & 0xFF;         // Red

                // Convert to 0-1 range
                float rBase = r / 255f;
                float gBase = g / 255f;
                float bBase = b / 255f;

                // Multiply base color by tint color (MCA style)
                float rOut = rBase * rTintF;
                float gOut = gBase * gTintF;
                float bOut = bBase * bTintF;

                // Clamp to [0,1] and convert back to 0-255
                rOut = Math.max(0, Math.min(1, rOut));
                gOut = Math.max(0, Math.min(1, gOut));
                bOut = Math.max(0, Math.min(1, bOut));

                int rInt = (int) (rOut * 255);
                int gInt = (int) (gOut * 255);
                int bInt = (int) (bOut * 255);

                // Write back in ABGR format
                int out = (a << 24) | (bInt << 16) | (gInt << 8) | rInt;
                base.setPixelRGBA(x, y, out);
            }
        }
    }


    private static void applyOverlayNative(NativeImage base, NativeImage overlayLoc) {
        Minecraft mc = Minecraft.getInstance();


        int width = Math.min(base.getWidth(), overlayLoc.getWidth());
        int height = Math.min(base.getHeight(), overlayLoc.getHeight());

        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                int overlayPixel = overlayLoc.getPixelRGBA(x, y);
                int basePixel = base.getPixelRGBA(x, y);

                int aO = (overlayPixel >> 24) & 0xFF;
                if (aO == 0) continue;

                int rO = (overlayPixel >> 16) & 0xFF;
                int gO = (overlayPixel >> 8) & 0xFF;
                int bO = overlayPixel & 0xFF;

                int aB = (basePixel >> 24) & 0xFF;
                int rB = (basePixel >> 16) & 0xFF;
                int gB = (basePixel >> 8) & 0xFF;
                int bB = basePixel & 0xFF;

                float alphaO = aO / 255f;
                float alphaB = aB / 255f;

                float outA = alphaO + alphaB * (1 - alphaO);
                float outR = (rO * alphaO + rB * alphaB * (1 - alphaO)) / outA;
                float outG = (gO * alphaO + gB * alphaB * (1 - alphaO)) / outA;
                float outB = (bO * alphaO + bB * alphaB * (1 - alphaO)) / outA;

                int blended =
                        ((int) (outA * 255) << 24) |
                                ((int) (outR) << 16) |
                                ((int) (outG) << 8) |
                                ((int) (outB));

                base.setPixelRGBA(x, y, blended);
            }
        }

        overlayLoc.close();

    }
    private static void applyOverlay(NativeImage base, ResourceLocation overlayLoc) {
        Minecraft mc = Minecraft.getInstance();
        try (InputStream input = mc.getResourceManager().getResource(overlayLoc).orElseThrow().open()) {
            NativeImage overlay = NativeImage.read(input);

            int width = Math.min(base.getWidth(), overlay.getWidth());
            int height = Math.min(base.getHeight(), overlay.getHeight());

            for (int x = 0; x < width; x++) {
                for (int y = 0; y < height; y++) {
                    int overlayPixel = overlay.getPixelRGBA(x, y);
                    int basePixel = base.getPixelRGBA(x, y);

                    int aO = (overlayPixel >> 24) & 0xFF;
                    if (aO == 0) continue;

                    int rO = (overlayPixel >> 16) & 0xFF;
                    int gO = (overlayPixel >> 8) & 0xFF;
                    int bO = overlayPixel & 0xFF;

                    int aB = (basePixel >> 24) & 0xFF;
                    int rB = (basePixel >> 16) & 0xFF;
                    int gB = (basePixel >> 8) & 0xFF;
                    int bB = basePixel & 0xFF;

                    float alphaO = aO / 255f;
                    float alphaB = aB / 255f;

                    float outA = alphaO + alphaB * (1 - alphaO);
                    float outR = (rO * alphaO + rB * alphaB * (1 - alphaO)) / outA;
                    float outG = (gO * alphaO + gB * alphaB * (1 - alphaO)) / outA;
                    float outB = (bO * alphaO + bB * alphaB * (1 - alphaO)) / outA;

                    int blended =
                            ((int) (outA * 255) << 24) |
                                    ((int) (outR) << 16) |
                                    ((int) (outG) << 8) |
                                    ((int) (outB));

                    base.setPixelRGBA(x, y, blended);
                }
            }

            overlay.close();
        } catch (Exception ignored) {
            // texture not found → skip
        }
    }
}