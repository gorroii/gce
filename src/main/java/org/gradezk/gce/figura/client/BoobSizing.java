package org.gradezk.gce.figura.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.minecraft.client.Minecraft;
import org.gradezk.gce.figura.model.FiguraModelPart;
import org.gradezk.gce.figura.model.FiguraRenderOptions;
import org.gradezk.gce.figura.model.Vertex;
import org.gradezk.gce.figura.parsers.BlockbenchModel;
import org.gradezk.gce.figura.parsers.FiguraAvatar;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector4f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Procedural breast sizing for the built-in female body layer.
 *
 * <p>The three art references shipped in {@code assets/gce/figura/body/} only
 * differ in the chest cube's size, so they are used as a size ramp:</p>
 *
 * <pre>
 *   0.0  boobs.bbmodel          (base)
 *   0.5  bigger_boobs.bbmodel   (mid reference)
 *   1.0  maximum_boobs.bbmodel  (maximum)
 * </pre>
 *
 * <p>Only the cube's {@code from}/{@code to} change, so UVs and texture
 * mapping are never touched. The cube is scaled on Y and Z only, anchored at
 * its raw {@code from} corner: with the authored 130° X rotation that corner is
 * the visible top of the chest, so the top stays put and the extra volume grows
 * down and out instead of sinking into the torso.</p>
 *
 * <p>The reference files also move the pivot/rotation around, but that motion
 * is not size: copying it makes the chest swing into the body as it grows.
 * Rotation is instead a size-scaled "droop strength": the authored chest points
 * 50° below horizontal, and the command-tunable strength scales that angle.
 * The full strength applies at size 0, eases to 80% by size 0.5, then holds
 * there, so larger chests lie a little flatter. {@code 1.0} is the art,
 * {@code 0.5} half the droop, {@code 0} points straight forward.</p>
 *
 * <p>A clip plane just inside the torso's back removes any geometry that would
 * poke through the player, no matter how large the chest gets.</p>
 */
public final class BoobSizing {

    public static final float STEP = 0.1f;
    /** Base multiplier on the authored downward tilt. 1 = art, 0 = horizontal. */
    public static final float DEFAULT_ROTATION = 1f;
    public static final float MIN_ROTATION = 0f;
    public static final float MAX_ROTATION = 2f;
    /** Droop retained once the chest reaches half size. */
    private static final float GROWN_ROTATION_FACTOR = 0.8f;
    /** Torso back sits at z = +2 in the boobs model's avatar space. */
    public static final float DEFAULT_CLIP_MAX_Z = 2f;

    private static final String BASE_MODEL = "assets/gce/figura/body/boobs.bbmodel";
    private static final String BIGGER_MODEL = "assets/gce/figura/body/bigger_boobs.bbmodel";
    private static final String MAXIMUM_MODEL = "assets/gce/figura/body/maximum_boobs.bbmodel";

    /** The chest faces +Z in the reference art; 180° X lays it horizontal. */
    private static final float HORIZONTAL_ROTATION = 180f;

    private static final Logger LOGGER = LoggerFactory.getLogger("gce-boobs");
    private static final Gson GSON = new GsonBuilder().create();
    private static final Type FILE_TYPE = new TypeToken<LinkedHashMap<String, State>>() { }.getType();
    private static final Map<UUID, State> STATES = new ConcurrentHashMap<>();

    private static volatile Shape[] shapes;
    private static boolean shapesLoaded;
    private static boolean loaded;
    private static boolean dirty;
    private static int tickCounter;

    private BoobSizing() {
    }

    // ------------------------------------------------------------------
    //  state
    // ------------------------------------------------------------------

    /** State for a player, creating the default (base size) on first use. */
    public static State get(UUID player) {
        load();
        return STATES.computeIfAbsent(player, key -> new State());
    }

    /** State for a player, or {@code null} when nothing has been tuned. */
    @Nullable
    public static State peek(UUID player) {
        load();
        return STATES.get(player);
    }

    public static float size(UUID player) {
        State state = peek(player);
        return state == null ? 0f : state.size;
    }

    public static float rotation(UUID player) {
        State state = peek(player);
        return state == null ? DEFAULT_ROTATION : state.rotation;
    }

    public static void step(UUID player, int direction) {
        State state = get(player);
        state.size = clamp(state.size + Math.signum(direction) * STEP, 0f, 1f);
        markDirty();
    }

    public static void setSize(UUID player, float size) {
        State state = get(player);
        state.size = clamp(size, 0f, 1f);
        markDirty();
    }

    public static void setRotation(UUID player, float strength) {
        State state = get(player);
        state.rotation = clamp(strength, MIN_ROTATION, MAX_ROTATION);
        markDirty();
    }

    public static void setClip(UUID player, boolean enabled, float maxZ) {
        State state = get(player);
        state.clip = enabled;
        state.clipMaxZ = maxZ;
        markDirty();
    }

    public static void reset(UUID player) {
        STATES.put(player, new State());
        markDirty();
    }

    /** Human readable state for commands and the action bar. */
    public static String describe(UUID player) {
        State state = get(player);
        return String.format(Locale.ROOT,
                "size %.2f (%.0f%%) | rotation %.2f base, %.2f now | clip %s at z %.2f",
                state.size, state.size * 100f, state.rotation,
                effectiveRotation(state.size, state.rotation),
                state.clip ? "on" : "off", state.clipMaxZ);
    }

    /**
     * Droop strength actually used at {@code size}: the full base value at
     * size 0, easing to 80% at size 0.5 and holding that for larger sizes.
     */
    public static float effectiveRotation(float size, float rotation) {
        return clamp(rotation, MIN_ROTATION, MAX_ROTATION) * rotationFactor(size);
    }

    private static float rotationFactor(float size) {
        float t = clamp(size, 0f, 1f);
        if (t >= 0.5f) {
            return GROWN_ROTATION_FACTOR;
        }
        return 1f - (1f - GROWN_ROTATION_FACTOR) * (t / 0.5f);
    }

    /**
     * Render options for the player's chest layer, or {@code null} when the
     * player has never tuned it or clipping is off.
     */
    @Nullable
    public static FiguraRenderOptions renderOptions(UUID player) {
        State state = peek(player);
        if (state == null || !state.clip) {
            return null;
        }
        // Keep z <= clipMaxZ. The visible front is -z in avatar space, so +z
        // is behind the player; this removes anything poking out past the back.
        return new FiguraRenderOptions(new Vector4f(0f, 0f, -1f, -state.clipMaxZ));
    }

    // ------------------------------------------------------------------
    //  procedural morph
    // ------------------------------------------------------------------

    /**
     * Applies the morph for {@code size} and droop {@code rotation} to the
     * loaded chest layer. Safe to call repeatedly; the vertex remap is based on
     * the part's current bounds, so the vertices stay a plain axis-aligned box.
     */
    public static void apply(FiguraAvatar avatar, float size, float rotation) {
        if (avatar == null) {
            return;
        }
        Shape target = shapeAt(size, rotation);
        if (target == null) {
            return;
        }
        FiguraModelPart cube = findChestCube(avatar.getRoot());
        if (cube == null) {
            return;
        }

        float oldFromX = cube.cubeFrom.x;
        float oldFromY = cube.cubeFrom.y;
        float oldFromZ = cube.cubeFrom.z;
        float oldToX = cube.cubeTo.x;
        float oldToY = cube.cubeTo.y;
        float oldToZ = cube.cubeTo.z;

        float scaleX = axisScale(oldFromX, oldToX, target.from[0], target.to[0]);
        float scaleY = axisScale(oldFromY, oldToY, target.from[1], target.to[1]);
        float scaleZ = axisScale(oldFromZ, oldToZ, target.from[2], target.to[2]);

        for (List<Vertex> vertices : cube.vertices.values()) {
            if (vertices == null) {
                continue;
            }
            for (int i = 0; i < vertices.size(); i++) {
                Vertex v = vertices.get(i);
                vertices.set(i, new Vertex(
                        target.from[0] + (v.x - oldFromX) * scaleX,
                        target.from[1] + (v.y - oldFromY) * scaleY,
                        target.from[2] + (v.z - oldFromZ) * scaleZ,
                        v.u, v.v, v.nx, v.ny, v.nz));
            }
        }

        cube.cubeFrom.set(target.from[0], target.from[1], target.from[2]);
        cube.cubeTo.set(target.to[0], target.to[1], target.to[2]);
        cube.customization.setPivot(target.origin[0], target.origin[1], target.origin[2]);
        cube.customization.setRot(target.rotation[0], target.rotation[1], target.rotation[2]);
    }

    private static float axisScale(float oldFrom, float oldTo, float newFrom, float newTo) {
        float oldSize = oldTo - oldFrom;
        if (Math.abs(oldSize) < 1.0e-6f) {
            return 1f;
        }
        return (newTo - newFrom) / oldSize;
    }

    @Nullable
    private static FiguraModelPart findChestCube(FiguraModelPart part) {
        if (part == null) {
            return null;
        }
        if ("physBoob".equalsIgnoreCase(part.name)) {
            for (FiguraModelPart child : part.children) {
                if (child.isCube && !child.vertices.isEmpty()) {
                    return child;
                }
            }
        }
        for (FiguraModelPart child : part.children) {
            FiguraModelPart found = findChestCube(child);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------
    //  reference shapes
    // ------------------------------------------------------------------

    /**
     * Target cube for one size. The reference models supply the Y/Z scale
     * factors only; the authored pivot and X rotation stay fixed apart from the
     * tunable droop strength.
     */
    @Nullable
    private static Shape shapeAt(float size, float rotation) {
        Shape[] loaded = loadShapes();
        if (loaded == null) {
            return null;
        }
        Shape base = loaded[0];
        Shape bigger = loaded[1];
        Shape maximum = loaded[2];

        float baseHeight = base.to[1] - base.from[1];
        float baseDepth = base.to[2] - base.from[2];
        if (Math.abs(baseHeight) < 1.0e-6f || Math.abs(baseDepth) < 1.0e-6f) {
            return null;
        }
        float midY = extent(bigger.from[1], bigger.to[1]) / baseHeight;
        float midZ = extent(bigger.from[2], bigger.to[2]) / baseDepth;
        float maxY = extent(maximum.from[1], maximum.to[1]) / baseHeight;
        float maxZ = extent(maximum.from[2], maximum.to[2]) / baseDepth;

        float t = clamp(size, 0f, 1f);
        float scaleY = keyframe(t, midY, maxY);
        float scaleZ = keyframe(t, midZ, maxZ);

        float[] from = copy(base.from);
        float[] to = copy(base.to);
        // Grow from the raw `from` corner: with the authored X rotation it is
        // the visible top of the chest, so the top edge stays put as it grows.
        to[1] = from[1] + baseHeight * scaleY;
        to[2] = from[2] + baseDepth * scaleZ;

        float authored = base.rotation[0];
        float target = tilt(authored, effectiveRotation(size, rotation));
        float[] origin = copy(base.origin);
        // Changing the tilt also moves the anchored top corner, so translate
        // the cube (and its pivot) to keep that corner at its authored height.
        float shiftY = rotatedY(base.from[1], base.from[2], base.origin, authored)
                - rotatedY(from[1], from[2], base.origin, target);
        from[1] += shiftY;
        to[1] += shiftY;
        origin[1] += shiftY;

        float[] rot = copy(base.rotation);
        rot[0] = target;
        return new Shape(from, to, origin, rot);
    }

    private static float extent(float from, float to) {
        return Math.abs(to - from);
    }

    /**
     * Piecewise-linear size ramp through (0, 1), (0.5, mid), (1, maximum).
     * Monotonic, so the chest never briefly shrinks between steps.
     */
    private static float keyframe(float t, float mid, float max) {
        if (t <= 0.5f) {
            return 1f + (mid - 1f) * (t / 0.5f);
        }
        return mid + (max - mid) * ((t - 0.5f) / 0.5f);
    }

    /** Y of a point after an X rotation around a pivot. */
    private static float rotatedY(float y, float z, float[] origin, float degrees) {
        double angle = Math.toRadians(degrees);
        float dy = y - origin[1];
        float dz = z - origin[2];
        return (float) (dy * Math.cos(angle) - dz * Math.sin(angle) + origin[1]);
    }

    /** Reduces the authored downward tilt by {@code strength}. */
    private static float tilt(float authoredX, float strength) {
        float down = HORIZONTAL_ROTATION - authoredX;
        float value = HORIZONTAL_ROTATION - down * clamp(strength, MIN_ROTATION, MAX_ROTATION);
        // Never past straight down, never above horizontal.
        return clamp(value, 95f, HORIZONTAL_ROTATION);
    }

    @Nullable
    private static Shape[] loadShapes() {
        if (shapesLoaded) {
            return shapes;
        }
        synchronized (BoobSizing.class) {
            if (shapesLoaded) {
                return shapes;
            }
            Shape base = readShape(BASE_MODEL);
            if (base == null) {
                LOGGER.warn("Missing base chest model {}", BASE_MODEL);
                shapesLoaded = true;
                return null;
            }
            Shape bigger = readShape(BIGGER_MODEL);
            Shape maximum = readShape(MAXIMUM_MODEL);
            if (bigger == null) {
                LOGGER.warn("Missing bigger chest reference {}; using the base", BIGGER_MODEL);
                bigger = base;
            }
            if (maximum == null) {
                LOGGER.warn("Missing maximum chest reference {}; using the mid reference", MAXIMUM_MODEL);
                maximum = bigger;
            }
            shapes = new Shape[]{base, bigger, maximum};
            shapesLoaded = true;
            return shapes;
        }
    }

    @Nullable
    private static Shape readShape(String resource) {
        try (InputStream in = BoobSizing.class.getClassLoader().getResourceAsStream(resource)) {
            if (in == null) {
                return null;
            }
            String json = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            BlockbenchModel model = GSON.fromJson(json, BlockbenchModel.class);
            if (model == null || model.elements == null) {
                return null;
            }
            BlockbenchModel.Element cube = null;
            for (BlockbenchModel.Element element : model.elements) {
                if (element != null && "cube".equalsIgnoreCase(element.type)) {
                    cube = element;
                    if ("cube".equalsIgnoreCase(element.name)) {
                        break;
                    }
                }
            }
            if (cube == null || cube.from == null || cube.to == null) {
                return null;
            }
            return new Shape(
                    copy(cube.from),
                    copy(cube.to),
                    copy(cube.origin),
                    copy(cube.rotation));
        } catch (Exception e) {
            LOGGER.warn("Could not read chest reference {}: {}", resource, e.getMessage());
            return null;
        }
    }

    private static float[] copy(float[] source) {
        if (source == null || source.length < 3) {
            return new float[]{0f, 0f, 0f};
        }
        return new float[]{source[0], source[1], source[2]};
    }

    private record Shape(float[] from, float[] to, float[] origin, float[] rotation) {
    }

    // ------------------------------------------------------------------
    //  persistence
    // ------------------------------------------------------------------

    /** Saves pending changes at most once per second. */
    public static void tick() {
        if (!dirty) {
            tickCounter = 0;
            return;
        }
        if (++tickCounter >= 20) {
            tickCounter = 0;
            save();
        }
    }

    public static void saveNow() {
        save();
    }

    private static void markDirty() {
        dirty = true;
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    private static void load() {
        if (loaded) {
            return;
        }
        loaded = true;
        Path file = file();
        if (file == null || !Files.isRegularFile(file)) {
            return;
        }
        try {
            Map<String, State> map = GSON.fromJson(Files.readString(file), FILE_TYPE);
            if (map == null) {
                return;
            }
            for (Map.Entry<String, State> entry : map.entrySet()) {
                if (entry.getValue() == null) {
                    continue;
                }
                try {
                    STATES.put(UUID.fromString(entry.getKey()), entry.getValue());
                } catch (IllegalArgumentException ignored) {
                    // Ignore hand-edited keys that are not UUIDs.
                }
            }
        } catch (Exception e) {
            LOGGER.warn("Could not read chest sizing from {}: {}", file, e.getMessage());
        }
    }

    private static void save() {
        if (!dirty) {
            return;
        }
        Path file = file();
        if (file == null) {
            return;
        }
        try {
            Map<String, State> map = new LinkedHashMap<>();
            for (Map.Entry<UUID, State> entry : STATES.entrySet()) {
                map.put(entry.getKey().toString(), entry.getValue());
            }
            Files.createDirectories(file.getParent());
            Files.writeString(file, GSON.toJson(map, FILE_TYPE));
            dirty = false;
        } catch (Exception e) {
            LOGGER.warn("Could not save chest sizing to {}: {}", file, e.getMessage());
            dirty = false;
        }
    }

    @Nullable
    private static Path file() {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.gameDirectory == null) {
            return null;
        }
        return mc.gameDirectory.toPath().resolve("config").resolve("gce").resolve("figura").resolve("boobs.json");
    }

    /** Persisted sizing for one player. Public fields are Gson's schema. */
    public static final class State {
        /** 0 = base model, 0.5 = bigger reference, 1 = maximum. */
        public float size;
        /** Base multiplier on the authored downward tilt (1 = art, 0 = horizontal). */
        public float rotation = DEFAULT_ROTATION;
        public boolean clip = true;
        /** Keep geometry at or in front of this avatar-space Z (the torso back). */
        public float clipMaxZ = DEFAULT_CLIP_MAX_Z;
    }
}
