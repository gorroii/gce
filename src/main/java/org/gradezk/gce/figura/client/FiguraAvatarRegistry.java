package org.gradezk.gce.figura.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import org.gradezk.gce.figura.parsers.FiguraAvatar;
import org.gradezk.gce.figura.parsers.FiguraModelLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Client-side cache of loaded Figura model stacks. Every player gets a
 * {@link FiguraPlayerModel} (which may be empty) so hair layers can be added
 * automatically from the editor data.
 *
 * <p>Base avatar auto-discovery looks in
 * {@code config/gce/figura/<player name>/} then {@code <uuid>/}.</p>
 */
public final class FiguraAvatarRegistry {

    private static final Logger LOGGER = LoggerFactory.getLogger("gce-figura");
    private static final Map<UUID, FiguraPlayerModel> CACHE = new ConcurrentHashMap<>();
    private static final Map<String, String> BASE_ASSIGNMENTS = new ConcurrentHashMap<>();
    private static volatile boolean baseAssignmentsLoaded = false;

    private FiguraAvatarRegistry() {
    }

    public static Path getBaseDir() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("config").resolve("gce").resolve("figura");
    }

    public static FiguraPlayerModel getModel(AbstractClientPlayer player) {
        UUID uuid = player.getUUID();
        FiguraPlayerModel cached = CACHE.get(uuid);
        if (cached != null) {
            return cached;
        }
        return CACHE.computeIfAbsent(uuid, key -> new FiguraPlayerModel(tryAutoLoad(player)));
    }

    private static FiguraAvatar tryAutoLoad(AbstractClientPlayer player) {
        String name = player.getGameProfile().getName();

        // Explicit assignment from a previous session.
        loadBaseAssignments();
        String assigned = BASE_ASSIGNMENTS.get(name);
        if (assigned != null && !assigned.isBlank()) {
            Path path = Path.of(assigned);
            if (Files.exists(path)) {
                return loadPath(path);
            }
        }

        Path base = getBaseDir();
        Path byName = base.resolve(name);
        if (Files.isDirectory(byName)) {
            return loadPath(byName);
        }
        Path byUuid = base.resolve(player.getUUID().toString());
        if (Files.isDirectory(byUuid)) {
            return loadPath(byUuid);
        }
        return null;
    }

    /** Loads {@code pathOrName} as the base avatar for a player and remembers it. */
    public static FiguraAvatar loadFor(AbstractClientPlayer player, String pathOrName) {
        Path path = resolve(pathOrName);
        FiguraAvatar avatar = loadPath(path);
        if (avatar != null) {
            getModel(player).setBase(avatar);
            loadBaseAssignments();
            BASE_ASSIGNMENTS.put(player.getGameProfile().getName(), path.toAbsolutePath().toString());
            saveBaseAssignments();
        }
        return avatar;
    }

    /** Adds an overlay model (folder or single {@code .bbmodel}) to a player. */
    public static int addOverlayFor(AbstractClientPlayer player, String pathOrName) {
        FiguraPlayerModel model = getModel(player);
        model.addOverlay(pathOrName);
        return model.overlayCount();
    }

    public static void clear(AbstractClientPlayer player) {
        CACHE.put(player.getUUID(), new FiguraPlayerModel(null));
        loadBaseAssignments();
        if (BASE_ASSIGNMENTS.remove(player.getGameProfile().getName()) != null) {
            saveBaseAssignments();
        }
    }

    public static void reloadAll() {
        CACHE.clear();
        HAIR_PRESENCE.clear();
    }

    /** Re-reads the bundled default layers for every cached player. */
    public static void invalidateDefaults() {
        for (FiguraPlayerModel model : CACHE.values()) {
            model.invalidateDefaults();
        }
    }

    // ------------------------------------------------------------------
    //  remembered base model assignments
    // ------------------------------------------------------------------

    private static Path baseAssignmentsFile() {
        return getBaseDir().resolve("base_models.properties");
    }

    private static synchronized void loadBaseAssignments() {
        if (baseAssignmentsLoaded) {
            return;
        }
        baseAssignmentsLoaded = true;
        Path file = baseAssignmentsFile();
        if (!Files.isRegularFile(file)) {
            return;
        }
        Properties properties = new Properties();
        try (InputStream in = Files.newInputStream(file)) {
            properties.load(in);
        } catch (Exception e) {
            LOGGER.warn("Could not read base model assignments: {}", e.getMessage());
            return;
        }
        for (String name : properties.stringPropertyNames()) {
            String value = properties.getProperty(name);
            if (value != null && !value.isBlank()) {
                BASE_ASSIGNMENTS.put(name, value);
            }
        }
    }

    private static synchronized void saveBaseAssignments() {
        Path file = baseAssignmentsFile();
        try {
            Files.createDirectories(file.getParent());
            Properties properties = new Properties();
            properties.putAll(BASE_ASSIGNMENTS);
            try (OutputStream out = Files.newOutputStream(file)) {
                properties.store(out, "GCE Figura player -> base model path");
            }
        } catch (Exception e) {
            LOGGER.warn("Could not save base model assignments: {}", e.getMessage());
        }
    }

    // ------------------------------------------------------------------
    //  hair model discovery (used by SkinUtils)
    // ------------------------------------------------------------------

    private static final Map<Integer, Boolean> HAIR_PRESENCE = new ConcurrentHashMap<>();
    private static final Map<Integer, List<Path>> HAIR_OVERRIDES = new ConcurrentHashMap<>();
    private static volatile boolean overridesLoaded = false;

    /** True when a 3D hair model is configured for the given editor hair id. */
    public static boolean hasHairModel(int hairId) {
        if (hairId <= 0) {
            return false;
        }
        loadOverrides();
        if (!HAIR_OVERRIDES.getOrDefault(hairId, Collections.emptyList()).isEmpty()) {
            return true;
        }
        return HAIR_PRESENCE.computeIfAbsent(hairId, FiguraAvatarRegistry::findHairModel);
    }

    /** Registers {@code path} to be rendered when the editor hair id is {@code hairId}. */
    public static void setHairModel(int hairId, String pathOrName) {
        if (hairId <= 0) {
            return;
        }
        loadOverrides();
        Path path = resolve(pathOrName);
        HAIR_OVERRIDES.computeIfAbsent(hairId, k -> new ArrayList<>()).add(path);
        saveOverrides();
        HAIR_PRESENCE.remove(hairId);
        for (FiguraPlayerModel model : CACHE.values()) {
            model.invalidateHair();
        }
    }

    /** Removes all explicitly registered models for a hair id. */
    public static void clearHairModel(int hairId) {
        loadOverrides();
        HAIR_OVERRIDES.remove(hairId);
        saveOverrides();
        HAIR_PRESENCE.remove(hairId);
        for (FiguraPlayerModel model : CACHE.values()) {
            model.invalidateHair();
        }
    }

    public static List<Path> getHairOverrides(int hairId) {
        loadOverrides();
        return HAIR_OVERRIDES.getOrDefault(hairId, Collections.emptyList());
    }

    private static Path overridesFile() {
        return getBaseDir().resolve("hair_overrides.properties");
    }

    private static synchronized void loadOverrides() {
        if (overridesLoaded) {
            return;
        }
        overridesLoaded = true;
        Path file = overridesFile();
        if (!Files.isRegularFile(file)) {
            return;
        }
        Properties properties = new Properties();
        try (InputStream in = Files.newInputStream(file)) {
            properties.load(in);
        } catch (Exception e) {
            LOGGER.warn("Could not read hair overrides: {}", e.getMessage());
            return;
        }
        for (String key : properties.stringPropertyNames()) {
            try {
                int id = Integer.parseInt(key.trim());
                List<Path> paths = new ArrayList<>();
                for (String part : properties.getProperty(key).split(";")) {
                    if (!part.isBlank()) {
                        paths.add(Path.of(part.trim()));
                    }
                }
                if (!paths.isEmpty()) {
                    HAIR_OVERRIDES.put(id, paths);
                }
            } catch (Exception ignored) {
            }
        }
    }

    private static synchronized void saveOverrides() {
        Path file = overridesFile();
        try {
            Files.createDirectories(file.getParent());
            Properties properties = new Properties();
            for (Map.Entry<Integer, List<Path>> entry : HAIR_OVERRIDES.entrySet()) {
                StringBuilder builder = new StringBuilder();
                for (Path path : entry.getValue()) {
                    if (builder.length() > 0) {
                        builder.append(';');
                    }
                    builder.append(path);
                }
                properties.setProperty(Integer.toString(entry.getKey()), builder.toString());
            }
            try (OutputStream out = Files.newOutputStream(file)) {
                properties.store(out, "GCE Figura hair id -> model paths");
            }
        } catch (Exception e) {
            LOGGER.warn("Could not save hair overrides: {}", e.getMessage());
        }
    }

    private static boolean findHairModel(int hairId) {
        Path hairDir = getBaseDir().resolve("hair");
        if (!Files.isDirectory(hairDir)) {
            return false;
        }
        if (containsBbmodel(hairDir.resolve(Integer.toString(hairId)))
                || containsBbmodel(hairDir.resolve("hair" + hairId))) {
            return true;
        }
        return Files.isRegularFile(hairDir.resolve(hairId + ".bbmodel"))
                || Files.isRegularFile(hairDir.resolve("hair" + hairId + ".bbmodel"));
    }

    private static boolean containsBbmodel(Path path) {
        if (Files.isRegularFile(path)) {
            return path.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".bbmodel");
        }
        if (!Files.isDirectory(path)) {
            return false;
        }
        try (var stream = Files.walk(path, 3)) {
            return stream.filter(Files::isRegularFile)
                    .anyMatch(p -> p.getFileName().toString().toLowerCase(java.util.Locale.ROOT)
                            .endsWith(".bbmodel"));
        } catch (Exception e) {
            return false;
        }
    }

    public static Path resolve(String pathOrName) {
        Path path = Path.of(pathOrName);
        if (!path.isAbsolute()) {
            path = getBaseDir().resolve(pathOrName);
        }
        return path;
    }

    public static FiguraAvatar loadPath(Path path) {
        if (!Files.exists(path)) {
            LOGGER.warn("Figura path does not exist: {}", path);
            return null;
        }
        try {
            FiguraAvatar avatar = FiguraModelLoader.load(path);
            LOGGER.info("Loaded Figura model '{}' with {} physics bones and {} animations",
                    avatar.getName(), avatar.getPhysics().getBones().size(), avatar.getAnimations().size());
            return avatar;
        } catch (Exception e) {
            LOGGER.error("Failed to load Figura model from {}: {}", path, e.getMessage(), e);
            return null;
        }
    }
}
