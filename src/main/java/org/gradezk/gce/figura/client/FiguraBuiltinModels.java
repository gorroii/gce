package org.gradezk.gce.figura.client;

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
import java.util.Properties;

/**
 * Models that ship inside the mod jar and render on every player by default.
 *
 * <p>Order matters: the list is drawn in array order, after the base avatar
 * and before manual overlays / hair. To add another default layer drop a
 * {@code .bbmodel} (and optional {@code .physics.json}) under
 * {@code src/main/resources/assets/gce/figura/default/} and add its classpath
 * path to {@link #MODELS}. A fresh {@link FiguraAvatar} is created per player
 * because physics and animation state are mutable.</p>
 */
public final class FiguraBuiltinModels {

    private static final Logger LOGGER = LoggerFactory.getLogger("gce-figura");

    /**
     * Tail model used by the stress test. It is not a default layer: race
     * content (CountryRPG) owns the visible tail and its selection.
     */
    public static final String STRESS_TAIL_MODEL = "assets/gce/figura/stress/tail.bbmodel";

    /**
     * Classpath paths of the bundled default layers, in render order. Empty by
     * default; addons can register their own with {@link #register(String)}.
     */
    private static final List<String> MODELS = new ArrayList<>();

    private static volatile Boolean enabled;

    private FiguraBuiltinModels() {
    }

    public static boolean isEnabled() {
        if (enabled == null) {
            load();
        }
        return enabled;
    }

    public static void setEnabled(boolean value) {
        load();
        enabled = value;
        save();
    }

    /** Creates a fresh instance of every enabled default model. */
    public static List<FiguraAvatar> loadLayers() {
        if (!isEnabled()) {
            return Collections.emptyList();
        }
        List<String> models;
        synchronized (MODELS) {
            models = new ArrayList<>(MODELS);
        }
        List<FiguraAvatar> result = new ArrayList<>(models.size());
        for (String resource : models) {
            try {
                result.add(FiguraModelLoader.loadResource(resource));
            } catch (Exception e) {
                LOGGER.error("Failed to load bundled Figura model {}: {}", resource, e.getMessage(), e);
            }
        }
        return result;
    }

    public static int modelCount() {
        synchronized (MODELS) {
            return MODELS.size();
        }
    }

    /**
     * Adds a classpath {@code .bbmodel} to the default stack. Intended for
     * addons and for quickly testing a new bundled layer without editing the
     * initial list.
     */
    public static void register(String resourcePath) {
        if (resourcePath == null || resourcePath.isBlank()) {
            return;
        }
        synchronized (MODELS) {
            if (!MODELS.contains(resourcePath)) {
                MODELS.add(resourcePath);
            }
        }
        FiguraAvatarRegistry.invalidateDefaults();
    }

    private static Path settingsFile() {
        return FiguraAvatarRegistry.getBaseDir().resolve("default_models.properties");
    }

    private static synchronized void load() {
        if (enabled != null) {
            return;
        }
        boolean value = true;
        Path file = settingsFile();
        if (Files.isRegularFile(file)) {
            Properties properties = new Properties();
            try (InputStream in = Files.newInputStream(file)) {
                properties.load(in);
                value = Boolean.parseBoolean(properties.getProperty("enabled", "true"));
            } catch (Exception e) {
                LOGGER.warn("Could not read default model settings: {}", e.getMessage());
            }
        }
        enabled = value;
    }

    private static synchronized void save() {
        Path file = settingsFile();
        try {
            Files.createDirectories(file.getParent());
            Properties properties = new Properties();
            properties.setProperty("enabled", Boolean.toString(enabled != null && enabled));
            try (OutputStream out = Files.newOutputStream(file)) {
                properties.store(out, "GCE bundled Figura default models");
            }
        } catch (Exception e) {
            LOGGER.warn("Could not save default model settings: {}", e.getMessage());
        }
    }
}
