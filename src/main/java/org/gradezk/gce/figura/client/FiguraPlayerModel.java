package org.gradezk.gce.figura.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.gradezk.gce.AttachmentData.ClothesDataComponents;
import org.gradezk.gce.AttachmentData.IEditor;
import org.gradezk.gce.Utils.ColorUtils;
import org.gradezk.gce.figura.model.VanillaModelData;
import org.gradezk.gce.figura.parsers.FiguraAvatar;
import org.gradezk.gce.figura.parsers.FiguraModelLoader;
import org.joml.Matrix4f;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

/**
 * All Figura models rendered for a single player.
 *
 * <p>Layers are drawn back-to-front: the base avatar first, then any manual
 * overlays, then the editor-driven hair model. The hair model is chosen from
 * {@code config/gce/figura/hair/<hair id>/} and every {@code .bbmodel} in that
 * folder is stacked, so several models can be combined.</p>
 */
public final class FiguraPlayerModel {

    private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger("gce-figura");

    private FiguraAvatar base;
    private final List<FiguraAvatar> manualOverlays = new ArrayList<>();
    private List<FiguraAvatar> defaultLayers;
    private final Map<Integer, List<FiguraAvatar>> hairCache = new ConcurrentHashMap<>();
    private final Map<Integer, Long> hairCacheTime = new ConcurrentHashMap<>();

    public FiguraPlayerModel(FiguraAvatar base) {
        this.base = base;
    }

    public FiguraAvatar getBase() {
        return base;
    }

    public void setBase(FiguraAvatar base) {
        this.base = base;
    }

    public boolean isEmpty() {
        return base == null && getDefaultLayers().isEmpty()
                && manualOverlays.isEmpty() && hairCache.isEmpty();
    }

    /** Bundled default layers (e.g. the tail) for this player. */
    public List<FiguraAvatar> getDefaultLayers() {
        if (!FiguraBuiltinModels.isEnabled()) {
            return Collections.emptyList();
        }
        if (defaultLayers == null) {
            defaultLayers = FiguraBuiltinModels.loadLayers();
        }
        return defaultLayers;
    }

    /** Drops cached default layers so a settings change takes effect next frame. */
    public void invalidateDefaults() {
        defaultLayers = null;
    }

    public boolean hideVanilla() {
        return base != null && base.hideVanilla;
    }

    public void addOverlay(String pathOrName) {
        Path path = FiguraAvatarRegistry.resolve(pathOrName);
        List<FiguraAvatar> loaded = new ArrayList<>();
        loadModels(path, loaded, new LinkedHashSet<>());
        manualOverlays.addAll(loaded);
    }

    public void clearOverlays() {
        manualOverlays.clear();
    }

    public int overlayCount() {
        return manualOverlays.size();
    }

    /** Drops cached hair layers so they are reloaded on the next frame. */
    public void invalidateHair() {
        hairCache.clear();
        hairCacheTime.clear();
    }

    /** Every loaded layer for this player, in render order (used by F3 debug). */
    public List<FiguraAvatar> getRenderLayers(AbstractClientPlayer player) {
        IEditor editor = player.getData(ClothesDataComponents.PLAYER_EDITOR.get());
        List<FiguraAvatar> layers = new ArrayList<>();
        if (base != null) {
            layers.add(base);
        }
        layers.addAll(getDefaultLayers());
        layers.addAll(manualOverlays);
        layers.addAll(getHairLayers(editor.getHair()));
        return layers;
    }

    /** Human readable state for /gcefigura debug. */
    public String debugInfo(AbstractClientPlayer player) {
        IEditor editor = player.getData(ClothesDataComponents.PLAYER_EDITOR.get());
        List<FiguraAvatar> hair = getHairLayers(editor.getHair());
        StringBuilder builder = new StringBuilder();
        builder.append("hair=").append(editor.getHair())
                .append(" color=").append(ColorUtils.hex(editor.getHairColor()))
                .append(" base=").append(base == null ? "<none>"
                        : base.getName() + " @ " + base.getFolder())
                .append(" defaults=").append(getDefaultLayers().size())
                .append(" overlays=").append(manualOverlays.size())
                .append(" hairModels=").append(hair.size());
        boolean nativePhysics = false;
        for (FiguraAvatar layer : getRenderLayers(player)) {
            if (layer.getPhysics() != null && layer.getPhysics().isNativeActive()) {
                nativePhysics = true;
                break;
            }
        }
        builder.append(" physics=").append(nativePhysics ? "native" : "java");
        for (FiguraAvatar layer : hair) {
            builder.append(" [").append(layer.getName()).append(']');
        }
        return builder.toString();
    }

    // ------------------------------------------------------------------
    //  update / render
    // ------------------------------------------------------------------

    /**
     * @param avatarToWorld the exact matrix used to render this player's avatar
     *                      model (avatar units -> world), including the vanilla
     *                      entity transform and {@code FiguraAvatar.render}'s
     *                      compensation. Physics uses it directly so bones and
     *                      colliders can never drift from the rendered model.
     *                      Pass {@code null} outside the level pass (GUI player
     *                      previews), and a world-space transform is built
     *                      instead.
     */
    public void update(AbstractClientPlayer player, VanillaModelData vanilla, double timeTicks,
                       float partialTick, Matrix4f avatarToWorld) {
        IEditor editor = player.getData(ClothesDataComponents.PLAYER_EDITOR.get());
        List<FiguraAvatar> hair = getHairLayers(editor.getHair());

        if (avatarToWorld == null) {
            // GUI previews reuse LivingEntityRenderer with a non-world pose.
            // Keep simulation in world space so the in-world debug view and
            // collisions stay sane while the inventory is open.
            Vec3 pos = player.getPosition(partialTick);
            float bodyYaw = Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot);
            avatarToWorld = new Matrix4f()
                    .translate((float) pos.x, (float) pos.y, (float) pos.z)
                    .rotateY((float) Math.toRadians(180.0 - bodyYaw))
                    .scale(0.9375f * player.getScale())
                    .scale(1f / 16f);
        }

        if (base != null) {
            base.update(timeTicks, vanilla, avatarToWorld);
        }
        for (FiguraAvatar layer : getDefaultLayers()) {
            layer.update(timeTicks, vanilla, avatarToWorld);
        }
        for (FiguraAvatar overlay : manualOverlays) {
            overlay.update(timeTicks, vanilla, avatarToWorld);
        }
        for (FiguraAvatar layer : hair) {
            layer.update(timeTicks, vanilla, avatarToWorld);
        }
    }

    public void render(AbstractClientPlayer player, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay, float alpha, VanillaModelData vanilla,
                       boolean includeBase) {
        IEditor editor = player.getData(ClothesDataComponents.PLAYER_EDITOR.get());
        List<FiguraAvatar> hair = getHairLayers(editor.getHair());
        int hairTint = editor.getHairColor() & 0xFFFFFF;

        if (includeBase && base != null) {
            base.render(pose, buffers, light, overlay, alpha, vanilla, hairTint, "hair");
        }
        for (FiguraAvatar layer : getDefaultLayers()) {
            layer.render(pose, buffers, light, overlay, alpha, vanilla, hairTint, "hair");
        }
        for (FiguraAvatar layer : manualOverlays) {
            layer.render(pose, buffers, light, overlay, alpha, vanilla, hairTint, "hair");
        }
        for (FiguraAvatar layer : hair) {
            layer.render(pose, buffers, light, overlay, alpha, vanilla, hairTint, "hair");
        }
    }

    // ------------------------------------------------------------------
    //  hair layers
    // ------------------------------------------------------------------

    private List<FiguraAvatar> getHairLayers(int hairId) {
        if (hairId <= 0) {
            return Collections.emptyList();
        }
        List<FiguraAvatar> cached = hairCache.get(hairId);
        long now = System.currentTimeMillis();
        if (cached != null && !cached.isEmpty()) {
            return cached;
        }
        Long stamp = hairCacheTime.get(hairId);
        // Empty results are re-scanned periodically so dropping a model into a
        // folder while the game is running is picked up automatically.
        if (cached != null && stamp != null && now - stamp < 1500L) {
            return cached;
        }
        List<FiguraAvatar> loaded = loadHairLayers(hairId);
        hairCache.put(hairId, loaded);
        hairCacheTime.put(hairId, now);
        if (!loaded.isEmpty()) {
            LOGGER.info("Hair id {} loaded {} model(s)", hairId, loaded.size());
        }
        return loaded;
    }

    private List<FiguraAvatar> loadHairLayers(int hairId) {
        List<FiguraAvatar> result = new ArrayList<>();
        Set<Path> loadedFiles = new LinkedHashSet<>();
        Set<Path> roots = new LinkedHashSet<>();

        // Dedicated config folder first.
        Path baseDir = FiguraAvatarRegistry.getBaseDir();
        addRoot(roots, baseDir.resolve("hair"));
        addRoot(roots, baseDir);

        // The base model's own folder (and its parent) let a model sit next to
        // the avatar, e.g. Downloads/coding_/hair1.bbmodel or Downloads/hair1.bbmodel.
        addModelRoot(roots, base);
        for (FiguraAvatar overlay : manualOverlays) {
            addModelRoot(roots, overlay);
        }

        // Last resort: the game directory and the OS Downloads folder. This lets
        // models such as hair1.bbmodel be picked up without copying or commands.
        Path gameDir = Minecraft.getInstance().gameDirectory.toPath();
        addRoot(roots, gameDir.resolve("hair"));
        addRoot(roots, gameDir);
        String home = System.getProperty("user.home");
        if (home != null && !home.isBlank()) {
            Path downloads = Path.of(home, "Downloads");
            if (Files.isDirectory(downloads)) {
                addRoot(roots, downloads.resolve("hair"));
                addRoot(roots, downloads);
            }
        }

        for (Path root : roots) {
            String fileName = root.getFileName() == null ? "" : root.getFileName().toString();
            boolean hairRoot = fileName.equalsIgnoreCase("hair");

            List<FiguraAvatar> found = new ArrayList<>();
            loadFileIfPresent(root.resolve("hair" + hairId + ".bbmodel"), found, loadedFiles);
            if (hairRoot) {
                loadFileIfPresent(root.resolve(hairId + ".bbmodel"), found, loadedFiles);
                loadModels(root.resolve("hair" + hairId), found, loadedFiles);
                loadModels(root.resolve(Integer.toString(hairId)), found, loadedFiles);
            } else {
                loadModels(root.resolve("hair" + hairId), found, loadedFiles);
            }
            if (!found.isEmpty()) {
                // First location that has models wins, so the same hair id is not
                // duplicated by copies sitting in several search folders.
                result.addAll(found);
                break;
            }
        }

        // Explicitly registered paths (persisted by /gcefigura hairmodel).
        for (Path override : FiguraAvatarRegistry.getHairOverrides(hairId)) {
            loadModels(override, result, loadedFiles);
        }

        return result;
    }

    private static void addModelRoot(Set<Path> roots, FiguraAvatar avatar) {
        if (avatar == null || avatar.getFolder() == null) {
            return;
        }
        Path folder = avatar.getFolder();
        addRoot(roots, folder);
        addRoot(roots, folder.resolve("hair"));
        Path parent = folder.getParent();
        if (parent != null) {
            addRoot(roots, parent);
            addRoot(roots, parent.resolve("hair"));
        }
    }

    private static void addRoot(Set<Path> roots, Path root) {
        if (root != null) {
            roots.add(root.toAbsolutePath().normalize());
        }
    }

    private static void loadModels(Path path, List<FiguraAvatar> out, Set<Path> loadedFiles) {
        if (Files.isRegularFile(path)) {
            loadFileIfPresent(path, out, loadedFiles);
            return;
        }
        if (!Files.isDirectory(path)) {
            return;
        }
        List<Path> models = new ArrayList<>();
        try (Stream<Path> stream = Files.walk(path, 3)) {
            stream.filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".bbmodel"))
                    .sorted()
                    .forEach(models::add);
        } catch (Exception e) {
            return;
        }
        for (Path model : models) {
            loadFileIfPresent(model, out, loadedFiles);
        }
    }

    private static void loadFileIfPresent(Path file, List<FiguraAvatar> out, Set<Path> loadedFiles) {
        if (!Files.isRegularFile(file)) {
            return;
        }
        Path key = file.toAbsolutePath().normalize();
        if (!loadedFiles.add(key)) {
            return;
        }
        try {
            out.add(FiguraModelLoader.load(file));
        } catch (Exception e) {
            LOGGER.error("Failed to load Figura model {}: {}", file, e.getMessage(), e);
        }
    }
}
