package org.gradezk.gce.figura.parsers;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import org.gradezk.gce.figura.animation.AnimationTrack;
import org.gradezk.gce.figura.animation.FiguraAnimation;
import org.gradezk.gce.figura.animation.Interpolation;
import org.gradezk.gce.figura.animation.Keyframe;
import org.gradezk.gce.figura.animation.TransformType;
import org.gradezk.gce.figura.model.FiguraModelPart;
import org.gradezk.gce.figura.model.FiguraTexture;
import org.gradezk.gce.figura.model.FiguraTextureSet;
import org.gradezk.gce.figura.model.ParentType;
import org.gradezk.gce.figura.model.PartCustomization;
import org.gradezk.gce.figura.model.Vertex;
import org.gradezk.gce.figura.physics.PhysBoneConfig;
import org.gradezk.gce.figura.physics.PhysBoneManager;
import org.joml.Vector3f;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

/**
 * Loads native Blockbench/Figura {@code .bbmodel} files directly into the
 * Java runtime. Supports both the classic outliner format and the Blockbench
 * 5.x format where group metadata lives in the top-level {@code groups} array.
 */
public final class FiguraModelLoader {

    private static final Gson GSON = new GsonBuilder().create();
    private static final AtomicInteger TEXTURE_COUNTER = new AtomicInteger();
    /** Classpath models reuse their registered textures across players. */
    private static final Map<String, TextureData> RESOURCE_TEXTURES = new HashMap<>();

    private static final Map<String, float[][]> FACE_DATA = Map.of(
            "n", new float[][]{{1, 0, 0}, {0, 0, 0}, {0, 1, 0}, {1, 1, 0}, {0, 0, -1}},
            "s", new float[][]{{0, 0, 1}, {1, 0, 1}, {1, 1, 1}, {0, 1, 1}, {0, 0, 1}},
            "e", new float[][]{{1, 0, 1}, {1, 0, 0}, {1, 1, 0}, {1, 1, 1}, {1, 0, 0}},
            "w", new float[][]{{0, 0, 0}, {0, 0, 1}, {0, 1, 1}, {0, 1, 0}, {-1, 0, 0}},
            "u", new float[][]{{0, 1, 1}, {1, 1, 1}, {1, 1, 0}, {0, 1, 0}, {0, 1, 0}},
            "d", new float[][]{{0, 0, 0}, {1, 0, 0}, {1, 0, 1}, {0, 0, 1}, {0, -1, 0}});

    private static final String[] FACE_DIRECTIONS = {"n", "s", "e", "w", "u", "d"};
    private static final String[] FACE_NAMES = {"north", "south", "east", "west", "up", "down"};
    private static final float[][] UV_VALUES = {{0, 1}, {1, 1}, {1, 0}, {0, 0}};

    private FiguraModelLoader() {
    }

    public static FiguraAvatar load(Path source) throws Exception {
        Path folder;
        Path modelFile;
        if (Files.isRegularFile(source)) {
            modelFile = source;
            folder = source.getParent();
        } else {
            folder = source;
            modelFile = findModelFile(folder);
        }
        String json = Files.readString(modelFile, StandardCharsets.UTF_8);
        String fileName = modelFile.getFileName().toString();
        String avatarName = fileName.replaceFirst("(?i)\\.bbmodel$", "");
        return parse(json, folder, null, avatarName, readSidecar(modelFile),
                FiguraModelLoader.class.getClassLoader(), 0);
    }

    /**
     * Loads a model that ships inside the mod jar. Textures are normally
     * embedded in the {@code .bbmodel}, so no filesystem folder is needed.
     * The optional {@code <name>.physics.json} sidecar is read from the same
     * classpath directory.
     */
    public static FiguraAvatar loadResource(String resourcePath) throws Exception {
        return loadResource(resourcePath, FiguraModelLoader.class.getClassLoader(), 0);
    }

    /**
     * Loads a bundled model through another mod's class loader. A non-zero
     * {@code tintColor} recolours every model texture with the same luminance
     * mapping the skin pipeline uses, so horns/body pieces match the skin tone.
     */
    public static FiguraAvatar loadResource(String resourcePath, Class<?> owner, int tintColor) throws Exception {
        ClassLoader loader = owner == null ? FiguraModelLoader.class.getClassLoader() : owner.getClassLoader();
        return loadResource(resourcePath, loader, tintColor);
    }

    public static FiguraAvatar loadResource(String resourcePath, ClassLoader loader, int tintColor) throws Exception {
        String json = readResourceText(resourcePath, loader);
        String fileName = resourcePath.substring(resourcePath.lastIndexOf('/') + 1);
        String base = fileName.replaceFirst("(?i)\\.bbmodel$", "");
        String sidecarPath = resourcePath.substring(0, resourcePath.length() - fileName.length())
                + base + ".physics.json";
        return parse(json, null, resourcePath, base, readResourceTextOrNull(sidecarPath, loader),
                loader, tintColor);
    }

    /** True when a model (or sidecar) exists on the mod classpath. */
    public static boolean hasResource(String resourcePath) {
        return hasResource(resourcePath, FiguraModelLoader.class.getClassLoader());
    }

    public static boolean hasResource(String resourcePath, ClassLoader loader) {
        if (resourcePath == null || resourcePath.isBlank() || loader == null) {
            return false;
        }
        try (InputStream in = loader.getResourceAsStream(resourcePath)) {
            return in != null;
        } catch (IOException e) {
            return false;
        }
    }

    private static FiguraAvatar parse(String json, Path folder, String resourcePath,
                                      String avatarName, String sidecarJson,
                                      ClassLoader resourceLoader, int tintColor) throws Exception {
        JsonObject jsonRoot = JsonParser.parseString(json).getAsJsonObject();
        BlockbenchModel model = GSON.fromJson(jsonRoot, BlockbenchModel.class);

        if (model == null || model.meta == null) {
            throw new IOException("Invalid Blockbench model: missing metadata");
        }
        if (model.meta.model_format != null
                && !model.meta.model_format.equals("free")
                && !model.meta.model_format.toLowerCase(Locale.ROOT).contains("figura")) {
            throw new IOException("Unsupported model format: " + model.meta.model_format);
        }
        if (model.meta.format_version != null) {
            try {
                int major = Integer.parseInt(model.meta.format_version.split("\\.")[0]);
                if (major < 4) {
                    throw new IOException("Blockbench model is too old: " + model.meta.format_version);
                }
            } catch (NumberFormatException ignored) {
                // Be lenient with unusual format strings.
            }
        }

        TextureData textures = loadTextureData(model, folder, resourcePath, resourceLoader, tintColor);
        Map<String, FiguraModelPart> elementParts = new HashMap<>();
        if (model.elements != null) {
            for (BlockbenchModel.Element element : model.elements) {
                if (element == null || element.uuid == null) {
                    continue;
                }
                if (element.export != null && !element.export) {
                    continue;
                }
                String type = element.type == null ? "cube" : element.type.toLowerCase(Locale.ROOT);
                if (!type.equals("cube") && !type.equals("mesh")) {
                    continue;
                }
                elementParts.put(element.uuid, parseElement(element, textures));
            }
        }

        Map<String, BlockbenchModel.GroupElement> groupMap = new HashMap<>();
        if (model.groups != null) {
            for (BlockbenchModel.GroupElement group : model.groups) {
                if (group != null && group.uuid != null) {
                    groupMap.put(group.uuid, group);
                }
            }
        }

        Map<String, FiguraModelPart> groupParts = new HashMap<>();
        PartCustomization rootCustomization = new PartCustomization();
        rootCustomization.needsMatrixRecalculation = true;
        FiguraModelPart root = new FiguraModelPart("models", rootCustomization);
        parseOutliner(model.outliner, root, elementParts, groupMap, groupParts);

        List<FiguraAnimation> animations = parseAnimations(model.animations, groupParts);

        boolean hideVanilla = folder != null && readHideVanilla(folder);
        List<PhysBoneConfig> physicsConfig = readPhysicsConfig(sidecarJson);
        PhysBoneManager physics = PhysBoneManager.scan(root, physicsConfig);

        return new FiguraAvatar(avatarName, folder, root,
                textures.sets, animations, physics, hideVanilla);
    }

    private static Path findModelFile(Path folder) throws IOException {
        Path preferred = folder.resolve("model.bbmodel");
        if (Files.isRegularFile(preferred)) {
            return preferred;
        }
        try (Stream<Path> stream = Files.list(folder)) {
            return stream.filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".bbmodel"))
                    .findFirst()
                    .orElseThrow(() -> new IOException("No .bbmodel file found in " + folder));
        }
    }

    private static boolean readHideVanilla(Path folder) {
        Path script = folder.resolve("script.lua");
        if (!Files.isRegularFile(script)) {
            // A plain Blockbench export is an accessory: never hide the player.
            return false;
        }
        try {
            String text = Files.readString(script, StandardCharsets.UTF_8).toLowerCase(Locale.ROOT);
            return text.contains("vanilla_model.player:setvisible(false)")
                    || text.contains("vanilla_model.armor:setvisible(false)");
        } catch (IOException e) {
            return false;
        }
    }

    private static String readSidecar(Path modelFile) {
        String fileName = modelFile.getFileName().toString();
        String base = fileName.replaceFirst("(?i)\\.bbmodel$", "");
        Path sidecar = modelFile.resolveSibling(base + ".physics.json");
        if (!Files.isRegularFile(sidecar)) {
            return null;
        }
        try {
            return Files.readString(sidecar, StandardCharsets.UTF_8);
        } catch (IOException e) {
            return null;
        }
    }

    private static String readResourceText(String resourcePath, ClassLoader loader) throws IOException {
        try (InputStream in = loader.getResourceAsStream(resourcePath)) {
            if (in == null) {
                throw new IOException("Missing bundled model resource: " + resourcePath);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static String readResourceTextOrNull(String resourcePath, ClassLoader loader) {
        try {
            return readResourceText(resourcePath, loader);
        } catch (IOException e) {
            return null;
        }
    }

    /**
     * Reads an optional {@code <model>.physics.json} sidecar. It mirrors the
     * PhysboneAPI Lua setters (the same values a script would call
     * {@code newPhysBone}/{@code setX} with) without executing Lua.
     */
    private static List<PhysBoneConfig> readPhysicsConfig(String sidecarJson) {
        if (sidecarJson == null || sidecarJson.isBlank()) {
            return List.of();
        }
        try {
            JsonObject json = JsonParser.parseString(sidecarJson).getAsJsonObject();
            JsonArray array = json.getAsJsonArray("bones");
            if (array == null) {
                return List.of();
            }
            List<PhysBoneConfig> result = new ArrayList<>();
            for (JsonElement element : array) {
                if (!element.isJsonObject()) {
                    continue;
                }
                JsonObject object = element.getAsJsonObject();
                if (!object.has("part") || object.get("part").isJsonNull()) {
                    continue;
                }
                PhysBoneConfig config = new PhysBoneConfig(object.get("part").getAsString());
                if (object.has("preset") && !object.get("preset").isJsonNull()) {
                    config.preset = object.get("preset").getAsString();
                }
                if (object.has("create") && !object.get("create").isJsonNull()) {
                    config.create = object.get("create").getAsBoolean();
                }
                if (object.has("chain") && !object.get("chain").isJsonNull()) {
                    config.chain = object.get("chain").getAsBoolean();
                }
                JsonObject set = object.getAsJsonObject("set");
                if (set != null) {
                    for (Map.Entry<String, JsonElement> entry : set.entrySet()) {
                        JsonElement value = entry.getValue();
                        float[] floats;
                        if (value.isJsonArray()) {
                            JsonArray arr = value.getAsJsonArray();
                            floats = new float[arr.size()];
                            for (int i = 0; i < arr.size(); i++) {
                                floats[i] = arr.get(i).getAsFloat();
                            }
                        } else {
                            floats = new float[]{value.getAsFloat()};
                        }
                        config.values.put(entry.getKey(), floats);
                    }
                }
                result.add(config);
            }
            return result;
        } catch (Exception ignored) {
            return List.of();
        }
    }

    // ------------------------------------------------------------------
    //  textures
    // ------------------------------------------------------------------

    private static final class TextureData {
        final List<FiguraTextureSet> sets = new ArrayList<>();
        final Map<Integer, String> idToBase = new HashMap<>();
        final Map<Integer, float[]> fixedSize = new HashMap<>();
        final Map<String, Integer> baseToSetIndex = new HashMap<>();
    }

    private static TextureData loadTextureData(BlockbenchModel model, Path folder,
                                               String resourcePath, ClassLoader loader,
                                               int tintColor) throws IOException {
        if (resourcePath == null) {
            return loadTextures(model, folder, null, loader, tintColor);
        }
        String key = resourcePath + '|' + tintColor + '|' + System.identityHashCode(loader);
        synchronized (RESOURCE_TEXTURES) {
            TextureData cached = RESOURCE_TEXTURES.get(key);
            if (cached != null) {
                return cached;
            }
            TextureData loaded = loadTextures(model, folder, resourcePath, loader, tintColor);
            RESOURCE_TEXTURES.put(key, loaded);
            return loaded;
        }
    }

    private static TextureData loadTextures(BlockbenchModel model, Path folder,
                                            String resourcePath, ClassLoader loader,
                                            int tintColor) throws IOException {
        TextureData data = new TextureData();
        float resolutionWidth = model.resolution != null && model.resolution.width > 0 ? model.resolution.width : 64f;
        float resolutionHeight = model.resolution != null && model.resolution.height > 0 ? model.resolution.height : 64f;

        if (model.textures == null) {
            return data;
        }

        // Blockbench allows unrelated textures to share a name (its default
        // name is literally "texture"). Figura rejects such models, but GCE has
        // to render them: keying sets only by name makes every face sample the
        // last image with that name, which shows up as wrong UVs and transparent
        // holes. Give colliding primaries a unique set key.
        String[] baseNames = new String[model.textures.length];
        char[] textureTypes = new char[model.textures.length];
        Map<String, Integer> primaryCounts = new HashMap<>();
        for (int i = 0; i < model.textures.length; i++) {
            TextureName name = textureName(model.textures, i);
            if (name == null) {
                continue;
            }
            baseNames[i] = name.base();
            textureTypes[i] = name.type();
            if (name.type() == 'd') {
                primaryCounts.merge(name.base(), 1, Integer::sum);
            }
        }

        Map<String, Integer> lastSetByBase = new HashMap<>();
        for (int i = 0; i < model.textures.length; i++) {
            BlockbenchModel.Texture texture = model.textures[i];
            if (texture == null) {
                continue;
            }

            char type = textureTypes[i];
            String baseName = baseNames[i];
            boolean duplicatePrimary = type == 'd'
                    && primaryCounts.getOrDefault(baseName, 0) > 1;

            byte[] bytes = loadTextureBytes(texture, folder, resourcePath, loader);
            NativeImage image = NativeImage.read(bytes);
            if (tintColor != 0) {
                applySkinToneTint(image, tintColor);
            }
            int width = image.getWidth();
            int height = image.getHeight();
            boolean semiTransparent = hasSemiTransparentPixels(image);
            ResourceLocation location = registerTexture(baseName, image);
            FiguraTexture figuraTexture = new FiguraTexture(baseName, location, width, height,
                    semiTransparent);

            String setKey;
            FiguraTextureSet set;
            if (duplicatePrimary) {
                setKey = baseName + "#" + i;
                set = findSet(data, setKey);
                if (set == null) {
                    set = new FiguraTextureSet(setKey);
                    data.sets.add(set);
                }
            } else if (type == 'd') {
                setKey = baseName;
                set = findSet(data, setKey);
                if (set == null) {
                    set = new FiguraTextureSet(setKey);
                    data.sets.add(set);
                }
            } else {
                // Emissive/normal/specular maps belong to the primary texture
                // with the same base name (the newest one if names collide).
                Integer index = lastSetByBase.get(baseName);
                set = index == null ? null : data.sets.get(index);
                if (set == null) {
                    setKey = baseName;
                    set = findSet(data, setKey);
                    if (set == null) {
                        set = new FiguraTextureSet(setKey);
                        data.sets.add(set);
                    }
                } else {
                    setKey = set.getBaseName();
                }
            }
            switch (type) {
                case 'e' -> set.setEmissive(figuraTexture);
                case 'n' -> set.setNormal(figuraTexture);
                case 's' -> set.setSpecular(figuraTexture);
                default -> set.setPrimary(figuraTexture);
            }

            int setIndex = data.sets.indexOf(set);
            lastSetByBase.put(baseName, setIndex);
            data.idToBase.put(i, setKey);
            data.baseToSetIndex.put(setKey, setIndex);

            float[] fixed;
            if (texture.width != null && texture.uv_width != null && texture.uv_width != 0
                    && texture.height != null && texture.uv_height != null && texture.uv_height != 0) {
                fixed = new float[]{texture.width / texture.uv_width, texture.height / texture.uv_height};
            } else {
                fixed = new float[]{width / resolutionWidth, height / resolutionHeight};
            }
            data.fixedSize.put(i, fixed);
        }
        return data;
    }

    private static FiguraTextureSet findSet(TextureData data, String baseName) {
        for (FiguraTextureSet candidate : data.sets) {
            if (candidate.getBaseName().equals(baseName)) {
                return candidate;
            }
        }
        return null;
    }

    private record TextureName(char type, String base) {
    }

    /**
     * Splits a Blockbench texture entry into its Figura texture type
     * ({@code d}/{@code e}/{@code n}/{@code s}) and base name.
     */
    private static TextureName textureName(BlockbenchModel.Texture[] textures, int index) {
        BlockbenchModel.Texture texture = textures[index];
        if (texture == null) {
            return null;
        }
        String rawName = texture.name == null ? "texture" + index : texture.name;
        if (rawName.toLowerCase(Locale.ROOT).endsWith(".png")) {
            rawName = rawName.substring(0, rawName.length() - 4);
        }
        char type = 'd';
        String baseName = rawName;
        if (rawName.endsWith("_e")) {
            type = 'e';
            baseName = rawName.substring(0, rawName.length() - 2);
        } else if (rawName.endsWith("_n")) {
            type = 'n';
            baseName = rawName.substring(0, rawName.length() - 2);
        } else if (rawName.endsWith("_s")) {
            type = 's';
            baseName = rawName.substring(0, rawName.length() - 2);
        }
        return new TextureName(type, baseName);
    }

    private static byte[] loadTextureBytes(BlockbenchModel.Texture texture, Path folder,
                                           String resourcePath, ClassLoader loader) throws IOException {
        if (texture.relative_path != null && !texture.relative_path.isBlank()) {
            String relative = texture.relative_path.replace('\\', '/');
            if (folder != null) {
                Path path = folder.resolve(relative).normalize();
                if (Files.isRegularFile(path)) {
                    return Files.readAllBytes(path);
                }
            }
            if (resourcePath != null && loader != null) {
                String baseDir = resourcePath.substring(0, resourcePath.lastIndexOf('/') + 1);
                try (InputStream in = loader.getResourceAsStream(baseDir + relative)) {
                    if (in != null) {
                        return in.readAllBytes();
                    }
                }
            }
        }
        if (texture.source != null && !texture.source.isBlank()) {
            String source = texture.source;
            int comma = source.indexOf(',');
            if (source.startsWith("data:") && comma >= 0) {
                return Base64.getDecoder().decode(source.substring(comma + 1));
            }
            try {
                return Base64.getDecoder().decode(source);
            } catch (IllegalArgumentException ignored) {
                // fall through
            }
        }
        if (folder != null) {
            Path avatarPng = folder.resolve("avatar.png");
            if (Files.isRegularFile(avatarPng)) {
                return Files.readAllBytes(avatarPng);
            }
        }
        throw new IOException("Missing texture data for " + texture.name);
    }

    /**
     * Recolours a model texture like the skin pipeline: keep each pixel's
     * luminance as shading and multiply it by the skin colour. This lets a
     * single neutral horn/body mesh match every skin tone.
     */
    private static void applySkinToneTint(NativeImage image, int color) {
        float tintR = ((color >> 16) & 0xFF) / 255f;
        float tintG = ((color >> 8) & 0xFF) / 255f;
        float tintB = (color & 0xFF) / 255f;
        for (int x = 0; x < image.getWidth(); x++) {
            for (int y = 0; y < image.getHeight(); y++) {
                int pixel = image.getPixelRGBA(x, y);
                int a = (pixel >>> 24) & 0xFF;
                if (a == 0) {
                    continue;
                }
                int b = (pixel >> 16) & 0xFF;
                int g = (pixel >> 8) & 0xFF;
                int r = pixel & 0xFF;
                float luminance = (0.299f * r + 0.587f * g + 0.114f * b) / 255f;
                int outR = Math.min(255, Math.round(tintR * luminance * 255f));
                int outG = Math.min(255, Math.round(tintG * luminance * 255f));
                int outB = Math.min(255, Math.round(tintB * luminance * 255f));
                image.setPixelRGBA(x, y, (a << 24) | (outB << 16) | (outG << 8) | outR);
            }
        }
    }

    /**
     * Scans a texture for partially transparent pixels. Fully opaque and fully
     * transparent pixels both work with the cutout pass, which is cheaper and
     * sorts correctly; only truly semi-transparent art needs blending.
     */
    private static boolean hasSemiTransparentPixels(NativeImage image) {
        try {
            for (int argb : image.makePixelArray()) {
                int alpha = (argb >>> 24) & 0xFF;
                if (alpha != 0 && alpha != 255) {
                    return true;
                }
            }
        } catch (RuntimeException ignored) {
            // Unknown pixel format: fall back to blending, which is always safe.
            return true;
        }
        return false;
    }

    private static ResourceLocation registerTexture(String baseName, NativeImage image) {
        Minecraft mc = Minecraft.getInstance();
        String safe = baseName.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9/._-]", "_");
        ResourceLocation location = ResourceLocation.fromNamespaceAndPath("gce",
                "figura/tex_" + safe + "_" + TEXTURE_COUNTER.incrementAndGet());
        DynamicTexture dynamic = new DynamicTexture(image);
        dynamic.load(mc.getResourceManager());
        mc.getTextureManager().register(location, dynamic);
        return location;
    }

    // ------------------------------------------------------------------
    //  elements
    // ------------------------------------------------------------------

    private static FiguraModelPart parseElement(BlockbenchModel.Element element, TextureData textures) {
        PartCustomization customization = new PartCustomization();
        customization.needsMatrixRecalculation = true;
        customization.visible = element.visibility == null || element.visibility;
        customization.setRot(array(element.rotation)[0], array(element.rotation)[1], array(element.rotation)[2]);
        custom_setPivot(customization, element.origin);

        boolean mesh = "mesh".equalsIgnoreCase(element.type);
        customization.partType = mesh ? PartCustomization.PartType.MESH : PartCustomization.PartType.CUBE;

        Map<Integer, List<Vertex>> vertices = new HashMap<>();
        List<Integer> facesByTexture = new ArrayList<>();
        for (int i = 0; i < textures.sets.size(); i++) {
            facesByTexture.add(0);
        }

        if (mesh) {
            readMesh(element, textures, vertices, facesByTexture);
        } else {
            readCuboid(element, textures, vertices, facesByTexture);
        }

        FiguraModelPart part = new FiguraModelPart(element.name == null ? "cube" : element.name, customization);
        part.vertices.putAll(vertices);
        part.facesByTexture.addAll(facesByTexture);
        if (!mesh) {
            float[] from = array(element.from);
            float[] to = array(element.to);
            float inflate = element.inflate;
            for (int i = 0; i < 3; i++) {
                from[i] -= inflate;
                to[i] += inflate;
            }
            part.isCube = true;
            part.cubeFrom.set(from[0], from[1], from[2]);
            part.cubeTo.set(to[0], to[1], to[2]);
            for (int f = 0; f < FACE_NAMES.length; f++) {
                if (element.faces != null && element.faces.has(FACE_NAMES[f])) {
                    JsonObject faceObj = element.faces.getAsJsonObject(FACE_NAMES[f]);
                    part.cubeFaces[f] = faceObj.has("texture") && !faceObj.get("texture").isJsonNull();
                }
            }
        }
        for (int i = 0; i < textures.sets.size(); i++) {
            part.textures.add(textures.sets.get(i));
        }
        return part;
    }

    private static void custom_setPivot(PartCustomization customization, float[] origin) {
        float[] piv = array(origin);
        customization.setPivot(piv[0], piv[1], piv[2]);
    }

    private static void readCuboid(BlockbenchModel.Element element, TextureData textures,
                                   Map<Integer, List<Vertex>> vertices, List<Integer> facesByTexture) {
        float[] from = array(element.from);
        float[] to = array(element.to);
        float inflate = element.inflate;
        for (int i = 0; i < 3; i++) {
            from[i] -= inflate;
            to[i] += inflate;
        }
        float[] diff = {to[0] - from[0], to[1] - from[1], to[2] - from[2]};

        if (element.faces == null) {
            return;
        }
        for (int f = 0; f < FACE_DIRECTIONS.length; f++) {
            String direction = FACE_DIRECTIONS[f];
            if (!element.faces.has(FACE_NAMES[f])) {
                continue;
            }
            JsonObject faceObj = element.faces.getAsJsonObject(FACE_NAMES[f]);
            if (!faceObj.has("texture") || faceObj.get("texture").isJsonNull()) {
                continue;
            }
            BlockbenchModel.CubeFace face = GSON.fromJson(faceObj, BlockbenchModel.CubeFace.class);
            Integer textureIndex = face.texture;
            String base = textures.idToBase.get(textureIndex);
            Integer setIndex = textures.baseToSetIndex.get(base);
            if (setIndex == null) {
                continue;
            }
            float[] fixed = textures.fixedSize.getOrDefault(textureIndex, new float[]{1, 1});
            float[] uv = face.uv == null ? new float[]{0, 0, 0, 0} : face.uv.clone();
            uv[0] *= fixed[0];
            uv[1] *= fixed[1];
            uv[2] *= fixed[0];
            uv[3] *= fixed[1];
            int rotation = (int) (face.rotation / 90f);
            float[] normal = FACE_DATA.get(direction)[4];

            List<Vertex> list = vertices.computeIfAbsent(setIndex, k -> new ArrayList<>());
            for (int i = 0; i < 4; i++) {
                float[] basis = FACE_DATA.get(direction)[i];
                float px = from[0] + diff[0] * basis[0];
                float py = from[1] + diff[1] * basis[1];
                float pz = from[2] + diff[2] * basis[2];
                float[] uvNorm = UV_VALUES[(i + rotation) % 4];
                float u = lerp(uvNorm[0], uv[0], uv[2]);
                float v = lerp(uvNorm[1], uv[1], uv[3]);
                list.add(new Vertex(px, py, pz, u, v, normal[0], normal[1], normal[2]));
            }
            facesByTexture.set(setIndex, facesByTexture.get(setIndex) + 1);
        }
    }

    private static void readMesh(BlockbenchModel.Element element, TextureData textures,
                                 Map<Integer, List<Vertex>> vertices, List<Integer> facesByTexture) {
        if (element.faces == null || element.vertices == null) {
            return;
        }
        float[] origin = array(element.origin);

        // name -> position
        Map<String, float[]> positions = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : element.vertices.entrySet()) {
            float[] value = jsonToFloat(entry.getValue().getAsJsonArray());
            positions.put(entry.getKey(), new float[]{
                    value[0] + origin[0], value[1] + origin[1], value[2] + origin[2]});
        }

        for (Map.Entry<String, JsonElement> entry : element.faces.entrySet()) {
            BlockbenchModel.MeshFace face = GSON.fromJson(entry.getValue(), BlockbenchModel.MeshFace.class);
            if (face.texture == null || face.vertices == null || face.uv == null
                    || face.vertices.length < 3 || face.vertices.length > 4) {
                continue;
            }
            String base = textures.idToBase.get(face.texture);
            Integer setIndex = textures.baseToSetIndex.get(base);
            if (setIndex == null) {
                continue;
            }
            float[] fixed = textures.fixedSize.getOrDefault(face.texture, new float[]{1, 1});

            String[] names = face.vertices.clone();
            if (names.length == 4) {
                reorderVertices(names, positions);
            }

            float[][] pos = new float[names.length][];
            float[][] uv = new float[names.length][];
            for (int i = 0; i < names.length; i++) {
                pos[i] = positions.get(names[i]);
                JsonArray uvArr = face.uv.getAsJsonArray(names[i]);
                float[] rawUv = uvArr == null ? new float[]{0, 0} : jsonToFloat(uvArr);
                uv[i] = new float[]{rawUv[0] * fixed[0], rawUv[1] * fixed[1]};
            }
            if (pos[0] == null || pos[1] == null || pos[2] == null) {
                continue;
            }

            Vector3f p1 = new Vector3f(pos[0]);
            Vector3f p2 = new Vector3f(pos[1]);
            Vector3f p3 = new Vector3f(pos[2]);
            Vector3f normal = p3.sub(p2).cross(p1.sub(p2)).normalize();

            List<Vertex> list = vertices.computeIfAbsent(setIndex, k -> new ArrayList<>());
            for (int i = 0; i < names.length; i++) {
                list.add(new Vertex(pos[i][0], pos[i][1], pos[i][2],
                        uv[i][0], uv[i][1], normal.x, normal.y, normal.z));
            }
            if (names.length == 3) {
                int last = 2;
                list.add(new Vertex(pos[last][0], pos[last][1], pos[last][2],
                        uv[last][0], uv[last][1], normal.x, normal.y, normal.z));
            }
            facesByTexture.set(setIndex, facesByTexture.get(setIndex) + 1);
        }
    }

    private static void reorderVertices(String[] names, Map<String, float[]> positions) {
        if (names.length != 4) {
            return;
        }
        float[] v1 = positions.get(names[0]);
        float[] v2 = positions.get(names[1]);
        float[] v3 = positions.get(names[2]);
        float[] v4 = positions.get(names[3]);
        if (v1 == null || v2 == null || v3 == null || v4 == null) {
            return;
        }
        if (oppositeSides(v2, v3, v1, v4)) {
            String temp = names[2];
            names[2] = names[1];
            names[1] = names[0];
            names[0] = temp;
        } else if (oppositeSides(v1, v2, v3, v4)) {
            String temp = names[2];
            names[2] = names[1];
            names[1] = temp;
        }
    }

    private static boolean oppositeSides(float[] line1, float[] line2, float[] p1, float[] p2) {
        Vector3f l = new Vector3f(line2).sub(new Vector3f(line1));
        Vector3f a = new Vector3f(p1).sub(new Vector3f(line1));
        Vector3f b = new Vector3f(p2).sub(new Vector3f(line1));
        return new Vector3f(l).cross(a).dot(new Vector3f(l).cross(b)) < 0;
    }

    private static void smoothNormals(Map<Integer, List<Vertex>> verticesByTexture) {
        Map<String, List<Vertex>> byPos = new HashMap<>();
        for (List<Vertex> list : verticesByTexture.values()) {
            for (Vertex v : list) {
                String key = v.x + "," + v.y + "," + v.z;
                byPos.computeIfAbsent(key, k -> new ArrayList<>(4)).add(v);
            }
        }
        for (List<Vertex> list : byPos.values()) {
            Vector3f sum = new Vector3f();
            for (Vertex v : list) {
                sum.add(v.nx, v.ny, v.nz);
            }
            if (sum.lengthSquared() < 1.0e-8f) {
                continue;
            }
            sum.normalize();
            for (int i = 0; i < list.size(); i++) {
                Vertex v = list.get(i);
                list.set(i, v.withNormal(sum));
            }
        }
    }

    // ------------------------------------------------------------------
    //  outliner
    // ------------------------------------------------------------------

    private static void parseOutliner(JsonArray outliner, FiguraModelPart parent,
                                      Map<String, FiguraModelPart> elementParts,
                                      Map<String, BlockbenchModel.GroupElement> groupMap,
                                      Map<String, FiguraModelPart> groupParts) {
        if (outliner == null) {
            return;
        }
        for (JsonElement entry : outliner) {
            if (entry.isJsonPrimitive()) {
                String uuid = entry.getAsString();
                FiguraModelPart element = elementParts.get(uuid);
                if (element != null) {
                    parent.addChild(element);
                    groupParts.put(uuid, element);
                    continue;
                }
                BlockbenchModel.GroupElement group = groupMap.get(uuid);
                if (group != null) {
                    FiguraModelPart part = createGroupPartFromMeta(uuid, group, elementParts, groupMap, groupParts);
                    if (part != null) {
                        parent.addChild(part);
                        groupParts.put(uuid, part);
                    }
                }
                continue;
            }
            if (!entry.isJsonObject()) {
                continue;
            }
            JsonObject object = entry.getAsJsonObject();
            String uuid = object.has("uuid") && !object.get("uuid").isJsonNull()
                    ? object.get("uuid").getAsString() : null;
            BlockbenchModel.GroupElement group = uuid == null ? null : groupMap.get(uuid);

            String name = object.has("name") && !object.get("name").isJsonNull()
                    ? object.get("name").getAsString()
                    : group != null && group.name != null ? group.name : "group";

            float[] origin = object.has("origin")
                    ? jsonToFloat(object.getAsJsonArray("origin"))
                    : group != null ? array(group.origin) : new float[]{0, 0, 0};
            float[] rotation = object.has("rotation")
                    ? jsonToFloat(object.getAsJsonArray("rotation"))
                    : group != null ? array(group.rotation) : new float[]{0, 0, 0};
            boolean visible = object.has("visibility")
                    ? object.get("visibility").getAsBoolean()
                    : group == null || group.visibility == null || group.visibility;

            PartCustomization customization = new PartCustomization();
            customization.needsMatrixRecalculation = true;
            customization.visible = visible;
            customization.setRot(rotation[0], rotation[1], rotation[2]);
            customization.setPivot(origin[0], origin[1], origin[2]);

            FiguraModelPart part = new FiguraModelPart(name, customization);
            part.uuid = uuid;
            part.parentType = ParentType.get(name);
            parent.addChild(part);
            if (uuid != null) {
                groupParts.put(uuid, part);
            }

            JsonArray children = object.has("children")
                    ? object.getAsJsonArray("children")
                    : group != null ? group.children : null;
            parseOutliner(children, part, elementParts, groupMap, groupParts);
        }
    }

    private static FiguraModelPart createGroupPartFromMeta(String uuid, BlockbenchModel.GroupElement group,
                                                           Map<String, FiguraModelPart> elementParts,
                                                           Map<String, BlockbenchModel.GroupElement> groupMap,
                                                           Map<String, FiguraModelPart> groupParts) {
        float[] origin = array(group.origin);
        float[] rotation = array(group.rotation);
        PartCustomization customization = new PartCustomization();
        customization.needsMatrixRecalculation = true;
        customization.visible = group.visibility == null || group.visibility;
        customization.setRot(rotation[0], rotation[1], rotation[2]);
        customization.setPivot(origin[0], origin[1], origin[2]);

        String name = group.name == null ? "group" : group.name;
        FiguraModelPart part = new FiguraModelPart(name, customization);
        part.uuid = uuid;
        part.parentType = ParentType.get(name);
        if (group.children != null) {
            parseOutliner(group.children, part, elementParts, groupMap, groupParts);
        }
        return part;
    }

    // ------------------------------------------------------------------
    //  animations
    // ------------------------------------------------------------------

    private static List<FiguraAnimation> parseAnimations(BlockbenchModel.Animation[] source,
                                                         Map<String, FiguraModelPart> groupParts) {
        List<FiguraAnimation> result = new ArrayList<>();
        if (source == null) {
            return result;
        }
        for (BlockbenchModel.Animation animation : source) {
            if (animation == null) {
                continue;
            }
            boolean loop = animation.loop != null && !animation.loop.equalsIgnoreCase("once");
            FiguraAnimation parsed = new FiguraAnimation(
                    animation.name == null ? "animation" : animation.name,
                    loop,
                    animation.override != null && animation.override,
                    animation.length);

            if (animation.animators != null) {
                for (Map.Entry<String, JsonElement> entry : animation.animators.entrySet()) {
                    FiguraModelPart target = groupParts.get(entry.getKey());
                    if (target == null || !entry.getValue().isJsonObject()) {
                        continue;
                    }
                    JsonObject animator = entry.getValue().getAsJsonObject();
                    if (!animator.has("keyframes")) {
                        continue;
                    }
                    Map<TransformType, List<Keyframe>> channels = new LinkedHashMap<>();
                    for (JsonElement kfElement : animator.getAsJsonArray("keyframes")) {
                        BlockbenchModel.KeyFrame keyFrame = GSON.fromJson(kfElement, BlockbenchModel.KeyFrame.class);
                        TransformType type = switch (keyFrame.channel == null ? "" : keyFrame.channel) {
                            case "position" -> TransformType.POSITION;
                            case "rotation" -> TransformType.ROTATION;
                            case "scale" -> TransformType.SCALE;
                            default -> null;
                        };
                        if (type == null) {
                            continue;
                        }
                        Vector3f pre = readKeyframeValue(keyFrame, 0, type == TransformType.SCALE ? 1f : 0f);
                        Vector3f end = keyFrame.data_points != null && keyFrame.data_points.size() > 1
                                ? readKeyframeValue(keyFrame, 1, type == TransformType.SCALE ? 1f : 0f)
                                : new Vector3f(pre);
                        Vector3f bl = arrayToVector(keyFrame.bezier_left_value);
                        Vector3f br = arrayToVector(keyFrame.bezier_right_value);
                        Vector3f blt = arrayToVector(keyFrame.bezier_left_time);
                        Vector3f brt = arrayToVector(keyFrame.bezier_right_time);
                        channels.computeIfAbsent(type, k -> new ArrayList<>())
                                .add(new Keyframe(keyFrame.time, Interpolation.parse(keyFrame.interpolation),
                                        pre, end, bl, br, blt, brt));
                    }
                    for (Map.Entry<TransformType, List<Keyframe>> channel : channels.entrySet()) {
                        channel.getValue().sort((a, b) -> Float.compare(a.time, b.time));
                        parsed.tracks.add(new AnimationTrack(target, channel.getKey(), channel.getValue()));
                    }
                }
            }

            if (parsed.length <= 0) {
                float max = 0;
                for (AnimationTrack track : parsed.tracks) {
                    for (Keyframe keyframe : track.keyframes) {
                        max = Math.max(max, keyframe.time);
                    }
                }
                if (max > 0) {
                    parsed.length = max;
                }
            }
            if (!parsed.tracks.isEmpty()) {
                result.add(parsed);
            }
        }
        return result;
    }

    private static Vector3f readKeyframeValue(BlockbenchModel.KeyFrame keyFrame, int pointIndex, float fallback) {
        if (keyFrame.data_points == null || keyFrame.data_points.size() <= pointIndex) {
            return new Vector3f(fallback, fallback, fallback);
        }
        BlockbenchModel.KeyFrameData data = GSON.fromJson(
                keyFrame.data_points.get(pointIndex), BlockbenchModel.KeyFrameData.class);
        return new Vector3f(
                parseFloat(data.x, fallback),
                parseFloat(data.y, fallback),
                parseFloat(data.z, fallback));
    }

    // ------------------------------------------------------------------
    //  helpers
    // ------------------------------------------------------------------

    private static float parseFloat(String value, float fallback) {
        try {
            return Float.parseFloat(value);
        } catch (Exception e) {
            return fallback;
        }
    }

    private static float[] array(float[] value) {
        return value == null ? new float[]{0, 0, 0} : value;
    }

    private static float[] jsonToFloat(JsonArray array) {
        if (array == null) {
            return new float[]{0, 0, 0};
        }
        float[] result = new float[array.size()];
        for (int i = 0; i < array.size(); i++) {
            JsonElement element = array.get(i);
            result[i] = element == null || element.isJsonNull() ? 0f : element.getAsFloat();
        }
        return result;
    }

    private static Vector3f arrayToVector(float[] values) {
        if (values == null || values.length < 3) {
            return new Vector3f();
        }
        return new Vector3f(values[0], values[1], values[2]);
    }

    private static float lerp(float delta, float start, float end) {
        return start + delta * (end - start);
    }
}
