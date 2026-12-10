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
import org.gradezk.gce.Client.EditorLock;
import org.gradezk.gce.Init.Item.ClothItem;
import org.gradezk.gce.gcemod;
import org.jetbrains.annotations.Nullable;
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

    // UUID-independent preview skins used by the tattoo tab. Key is the tattoo id.
    private static final Map<Integer, ResourceLocation> tattooPreviewCache = new ConcurrentHashMap<>();

    // Skin shown on the editor's fake preview entity. Rebuilt lazily when the
    // working editor data changes.
    private static volatile ResourceLocation editorPreviewSkin;
    private static volatile boolean editorPreviewDirty = true;

    // Non-player actors (villagers, NPCs) that carry a composed appearance.
    // Keyed by entity UUID and rebuilt when the sheet instance changes.
    private static final Map<UUID, NpcSkin> npcSkins = new ConcurrentHashMap<>();

    // Set while a non-player skin is being rendered (tattoo torso previews).
    private static final ThreadLocal<ResourceLocation> activePreviewSkin = new ThreadLocal<>();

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

    /** Drops the cached skin and immediately rebuilds it on the calling thread. */
    public static void refresh(UUID uuid) {
        invalidateCache(uuid);
        getOrCreateSkin(uuid);
    }

    public static void refresh(Player player) {
        refresh(player.getUUID());
    }

    private static ResourceLocation getFallbackSkin(UUID uuid) {
        // Return a safe fallback texture
        return GceTextures.skin("male");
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

            ResourceLocation outputLoc = getDynamicLocation(uuid);
            TextureManager tm = mc.getTextureManager();

            // Safe release of old texture
            safeRelease(tm, outputLoc);

            // In the character editor the player is shown without clothing so
            // the body and tattoos are visible. Everywhere else keeps clothing.
            boolean editorPreview = EditorLock.isOpen() && player == Minecraft.getInstance().player;
            NativeImage skin = composeSkin(mc, player, editor, null, !editorPreview);
            if (skin == null) {
                LOGGER.warn("Could not compose skin for {}", uuid);
                return getFallbackSkin(uuid);
            }

            registerTexture(mc, outputLoc, skin);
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

    /**
     * Composes a skin from the editor data. Clothing is optional; when
     * {@code onlyTattooId} is set only that tattoo is applied (used by the
     * tattoo-preview thumbnails), otherwise every configured layer is applied.
     */
    @Nullable
    private static NativeImage composeSkin(Minecraft mc, Player player, IEditor editor,
                                           @Nullable Integer onlyTattooId, boolean includeClothing) {
        ResourceLocation baseSkinLoc = GceTextures.skin(editor.getGender());

        NativeImage skin = loadImage(mc, baseSkinLoc);
        if (skin == null) {
            LOGGER.warn("Base skin texture not found: {}", baseSkinLoc);
            return null;
        }

        applyColorTint(skin, editor.getSkinColor());
        applyOverlay(skin, mc, GceTextures.eyeWhites(editor.isFemale()));

        NativeImage eyes = loadImage(mc, GceTextures.eyesBase());
        if (eyes != null) {
            applyColorTint(eyes, editor.getEyeColor());
            applyOverlayNative(skin, eyes);
        }

        if (onlyTattooId == null) {
            applyTattooLayers(skin, mc, editor);
        } else {
            applySingleTattooLayer(skin, mc, onlyTattooId);
        }

        if (includeClothing) {
            applyClothingLayers(skin, mc, player, editor.getGender());
        }

        applyHairLayers(skin, mc, editor);
        return skin;
    }

    // =====================================================================
    //  PUBLIC - TATTOO PREVIEW SKINS
    // =====================================================================

    /**
     * Returns a nude skin with only the given tattoo applied. Used by the
     * tattoo catalog and layer thumbnails. Rebuild after data changes with
     * {@link #invalidateTattooPreviews()}.
     */
    @Nullable
    public static ResourceLocation getTattooPreviewSkin(int tattooId, IEditor editor, Player player) {
        return tattooPreviewCache.computeIfAbsent(tattooId, id -> {
            Minecraft mc = Minecraft.getInstance();
            NativeImage skin = composeSkin(mc, player, editor, id, false);
            if (skin == null) {
                return null;
            }

            ResourceLocation outputLoc = ResourceLocation.fromNamespaceAndPath(
                    gcemod.MODID,
                    "dynamic/tattoo_preview_" + id
            );
            registerTexture(mc, outputLoc, skin);
            return outputLoc;
        });
    }

    /** Releases all tattoo-preview textures and clears the cache. */
    public static void invalidateTattooPreviews() {
        Minecraft mc = Minecraft.getInstance();
        for (ResourceLocation loc : tattooPreviewCache.values()) {
            if (mc != null) {
                safeRelease(mc.getTextureManager(), loc);
            }
        }
        tattooPreviewCache.clear();
    }

    public static void invalidateEditorPreviewSkin() {
        editorPreviewDirty = true;
    }

    /**
     * Builds (or returns) the skin used by the editor's fake preview entity.
     * The preview shows the body, eyes, tattoos and hair but never clothing,
     * exactly like the old live-player preview.
     */
    @Nullable
    public static ResourceLocation getOrCreateEditorPreviewSkin(IEditor editor, @Nullable Player carrier) {
        Minecraft mc = Minecraft.getInstance();
        ResourceLocation current = editorPreviewSkin;
        if (!editorPreviewDirty && current != null) {
            if (mc.getTextureManager().getTexture(current, null) != null) {
                return current;
            }
        }

        NativeImage skin = composeSkin(mc, carrier, editor, null, false);
        if (skin == null) {
            return GceTextures.skin(editor.getGender());
        }

        ResourceLocation outputLoc = ResourceLocation.fromNamespaceAndPath(
                gcemod.MODID, "dynamic/editor_preview");
        if (current != null) {
            safeRelease(mc.getTextureManager(), current);
        }

        registerTexture(mc, outputLoc, skin);

        editorPreviewSkin = outputLoc;
        editorPreviewDirty = false;
        return outputLoc;
    }

    /**
     * Builds (or returns) a composed skin for a non-player actor from an
     * {@link IEditor} sheet. Unlike {@link #getOrCreateEditorPreviewSkin}, the
     * result is cached per entity UUID, so every villager or NPC keeps its own
     * face while sharing one compositor with the player pipeline.
     *
     * <p>Clothing is never applied: actors use the body, eyes and hair only.
     * Call again with a different {@code editor} instance to rebuild.</p>
     */
    @Nullable
    public static ResourceLocation getOrCreateNpcSkin(UUID uuid, IEditor editor) {
        if (uuid == null || editor == null) {
            return null;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.getTextureManager() == null) {
            return null;
        }

        NpcSkin cached = npcSkins.get(uuid);
        if (cached != null && cached.editor() == editor
                && mc.getTextureManager().getTexture(cached.location(), null) != null) {
            return cached.location();
        }

        NativeImage skin = composeSkin(mc, null, editor, null, false);
        if (skin == null) {
            return GceTextures.skin(editor.getGender());
        }

        ResourceLocation outputLoc = getNpcSkinLocation(uuid);
        if (cached != null) {
            safeRelease(mc.getTextureManager(), cached.location());
        }
        registerTexture(mc, outputLoc, skin);
        npcSkins.put(uuid, new NpcSkin(editor, outputLoc));
        return outputLoc;
    }

    /** Releases the cached actor skin for one entity. */
    public static void invalidateNpcSkin(UUID uuid) {
        NpcSkin removed = npcSkins.remove(uuid);
        if (removed == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.getTextureManager() != null) {
            safeRelease(mc.getTextureManager(), removed.location());
        }
    }

    /** Releases every cached actor skin (level unload / resource reload). */
    public static void clearNpcSkins() {
        for (UUID uuid : new ArrayList<>(npcSkins.keySet())) {
            invalidateNpcSkin(uuid);
        }
    }

    private static ResourceLocation getNpcSkinLocation(UUID uuid) {
        return ResourceLocation.fromNamespaceAndPath(
                gcemod.MODID, "dynamic/npc_skin_" + uuid.toString().replace("-", ""));
    }

    /** Sets a one-off skin override for the next entity render. */
    public static void pushPreviewSkin(@Nullable ResourceLocation skin) {
        if (skin == null) {
            activePreviewSkin.remove();
        } else {
            activePreviewSkin.set(skin);
        }
    }

    public static void popPreviewSkin() {
        activePreviewSkin.remove();
    }

    @Nullable
    public static ResourceLocation getActivePreviewSkin() {
        return activePreviewSkin.get();
    }

    private static void applySingleTattooLayer(NativeImage skin, Minecraft mc, int tattooId) {
        ResourceLocation loc = GceTextures.tattoo(tattooId);
        NativeImage tattoo = loadImage(mc, loc);
        if (tattoo == null) {
            LOGGER.debug("Tattoo texture not found: {}", loc);
            return;
        }
        applyOverlayNative(skin, tattoo);
    }

    // =====================================================================
    //  PRIVATE - TATTOOS
    // =====================================================================

    private static void applyTattooLayers(NativeImage skin, Minecraft mc, IEditor editor) {
        for (TattooLayer layer : editor.getTattoos()) {
            ResourceLocation loc = GceTextures.tattoo(layer.id());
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

        NativeImage facialHair = loadImage(mc, GceTextures.facialHair(facialHairId));
        NativeImage hair       = loadImage(mc, GceTextures.hair(hairId));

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
     * Registers a composed image as a dynamic texture and forces it to load.
     * Every skin variant goes through this one path so the ordering cannot drift.
     */
    private static void registerTexture(Minecraft mc, ResourceLocation location, NativeImage image) {
        TextureManager tm = mc.getTextureManager();
        safeRelease(tm, location);

        DynamicTexture texture = new DynamicTexture(image);
        texture.load(mc.getResourceManager());
        tm.register(location, texture);
        tm.getTexture(location);
        registeredTextures.add(location);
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

    /** Cached actor skin plus the exact sheet instance it was composed from. */
    private record NpcSkin(IEditor editor, ResourceLocation location) {
    }
}