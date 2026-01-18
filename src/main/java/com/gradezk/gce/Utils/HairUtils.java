package com.gradezk.gce.Utils;

import com.gradezk.gce.Common.Caps.Player.IEditor;
import com.gradezk.gce.Common.Caps.Player.IEditorProvider;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

import java.awt.*;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static com.gradezk.gce.Utils.SkinUtils.applyColorTint;

public class HairUtils {
    private static final Map<UUID, ResourceLocation> hairCache = new HashMap<>();

    /**
     * Get or create a tinted hair texture for the player
     */
    public static ResourceLocation getOrCreateHairTexture(UUID uuid) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.level.getPlayerByUUID(uuid);

        if (player == null) {
            return new ResourceLocation("gce:textures/entity/player/hair/1.png"); // fallback
        }

        // Check cache first
        if (hairCache.containsKey(uuid)) {
            return hairCache.get(uuid);
        }

        int hairId = player.getCapability(IEditorProvider.Editor)
                .map(IEditor::getHair)
                .orElse(1);

        Color hairColor = player.getCapability(IEditorProvider.Editor)
                .map(IEditor::getHaircolor)
                .orElse(new Color(0xD2A679)); // default

        ResourceLocation baseHairLoc = new ResourceLocation("gce", "textures/entity/player/hair/" + hairId + ".png");

        TextureManager tm = mc.getTextureManager();
        ResourceLocation dynamicLoc = new ResourceLocation("gce", "dynamic/hair_" + uuid.toString().replace("-", ""));

        // Clean up old texture if exists
        if (tm.getTexture(dynamicLoc) != null) {
            tm.release(dynamicLoc);
        }

        try (InputStream input = mc.getResourceManager().getResource(baseHairLoc)
                .orElseThrow(() -> new IOException("Hair texture not found: " + baseHairLoc))
                .open()) {

            NativeImage base = NativeImage.read(input);
            applyColorTint(base, hairColor.getRed(), hairColor.getGreen(), hairColor.getBlue());

            DynamicTexture dyn = new DynamicTexture(base);
            tm.register(dynamicLoc, dyn);

            hairCache.put(uuid, dynamicLoc);
            return dynamicLoc;

        } catch (IOException e) {
            e.printStackTrace();
            // Fallback to base
            return baseHairLoc;
        }
    }

    /**
     * Create a preview hair texture with a specific hair ID and color
     * This is useful for hair selection previews where you want to show
     * a specific hair style with the player's current hair color
     */
    public static ResourceLocation getOrCreatePreviewHairTexture(UUID playerUUID, int previewHairId, Color hairColor) {
        Minecraft mc = Minecraft.getInstance();

        // Create a unique cache key for this preview
        String cacheKey = playerUUID.toString() + "_preview_" + previewHairId;
        ResourceLocation cachedPreview = hairCache.get(UUID.nameUUIDFromBytes(cacheKey.getBytes()));

        if (cachedPreview != null) {
            return cachedPreview;
        }

        ResourceLocation baseHairLoc = new ResourceLocation("gce", "textures/entity/player/hair/" + previewHairId + ".png");
        TextureManager tm = mc.getTextureManager();
        ResourceLocation dynamicLoc = new ResourceLocation("gce", "dynamic/hair_preview_" + cacheKey.replace("-", ""));

        // Clean up old texture if exists
        if (tm.getTexture(dynamicLoc) != null) {
            tm.release(dynamicLoc);
        }

        try (InputStream input = mc.getResourceManager().getResource(baseHairLoc)
                .orElseThrow(() -> new IOException("Hair texture not found: " + baseHairLoc))
                .open()) {

            NativeImage base = NativeImage.read(input);
            applyColorTint(base, hairColor.getRed(), hairColor.getGreen(), hairColor.getBlue());

            DynamicTexture dyn = new DynamicTexture(base);
            tm.register(dynamicLoc, dyn);

            hairCache.put(UUID.nameUUIDFromBytes(cacheKey.getBytes()), dynamicLoc);
            return dynamicLoc;

        } catch (IOException e) {
            e.printStackTrace();
            return baseHairLoc;
        }
    }

    /**
     * Clear hair cache for a specific player
     */
    public static void clearHairCache(Player player) {
        hairCache.remove(player.getUUID());

        // Also clear any preview textures for this player
        hairCache.entrySet().removeIf(entry ->
                entry.getKey().toString().startsWith(player.getUUID().toString() + "_preview_")
        );
    }

    /**
     * Clear all hair caches (useful when changing hair color in editor)
     */
    public static void clearAllHairCaches() {
        Minecraft mc = Minecraft.getInstance();
        TextureManager tm = mc.getTextureManager();

        // Release all dynamic textures
        for (ResourceLocation loc : hairCache.values()) {
            if (tm.getTexture(loc) != null) {
                tm.release(loc);
            }
        }

        hairCache.clear();
    }

    /**
     * Get base (un-tinted) hair texture
     * Useful for showing default hair styles
     */
    public static ResourceLocation getBaseHairTexture(int hairId) {
        return new ResourceLocation("gce", "textures/entity/player/hair/" + hairId + ".png");
    }
}