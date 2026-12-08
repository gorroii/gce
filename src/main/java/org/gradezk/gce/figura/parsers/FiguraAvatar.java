package org.gradezk.gce.figura.parsers;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.gradezk.gce.figura.animation.AnimationPlayer;
import org.gradezk.gce.figura.animation.FiguraAnimation;
import org.gradezk.gce.figura.model.FiguraModelPart;
import org.gradezk.gce.figura.model.FiguraRenderOptions;
import org.gradezk.gce.figura.model.FiguraTexture;
import org.gradezk.gce.figura.model.FiguraTextureSet;
import org.gradezk.gce.figura.model.RenderTypes;
import org.gradezk.gce.figura.model.VanillaModelData;
import org.gradezk.gce.figura.model.Vertex;
import org.gradezk.gce.figura.physics.PhysBoneManager;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** A fully loaded Figura avatar: model tree, textures, animations and physics. */
public final class FiguraAvatar {

    private final String name;
    private final Path folder;
    private final FiguraModelPart root;
    private final List<FiguraTextureSet> textureSets;
    private final List<FiguraAnimation> animations;
    private final AnimationPlayer animationPlayer = new AnimationPlayer();
    private final PhysBoneManager physics;

    public boolean hideVanilla;

    private double lastTick = Double.NaN;

    /** Cached bounds used as the pivot for interactive body-part tuning. */
    private Bounds tuningBounds;
    /** Physics needs one frame to initialise before the bounds are meaningful. */
    private int updateTicks;

    public FiguraAvatar(String name, Path folder, FiguraModelPart root,
                        List<FiguraTextureSet> textureSets, List<FiguraAnimation> animations,
                        PhysBoneManager physics, boolean hideVanilla) {
        this.name = name;
        this.folder = folder;
        this.root = root;
        this.textureSets = textureSets;
        this.animations = animations;
        this.physics = physics;
        this.hideVanilla = hideVanilla;

        if (!animations.isEmpty()) {
            animationPlayer.setAnimation(animations.get(0));
        }
    }

    public String getName() {
        return name;
    }

    public Path getFolder() {
        return folder;
    }

    public FiguraModelPart getRoot() {
        return root;
    }

    public List<FiguraTextureSet> getTextureSets() {
        return textureSets;
    }

    public List<FiguraAnimation> getAnimations() {
        return animations;
    }

    public AnimationPlayer getAnimationPlayer() {
        return animationPlayer;
    }

    public PhysBoneManager getPhysics() {
        return physics;
    }

    // ------------------------------------------------------------------
    //  update
    // ------------------------------------------------------------------

    public void update(double timeTicks, VanillaModelData vanilla) {
        update(timeTicks, vanilla, new org.joml.Matrix4f());
    }

    public void update(double timeTicks, VanillaModelData vanilla,
                       org.joml.Matrix4f modelToWorld) {
        update(timeTicks, vanilla, modelToWorld, timeTicks, true);
    }

    /**
     * @param physicsTime monotonic physics clock in ticks. Unlike
     *                    {@code timeTicks} it does not stop while a menu pauses
     *                    the game, so bones keep settling in inventory/editor
     *                    previews.
     * @param advance     false when this avatar was already advanced earlier in
     *                    the same render frame; physics then only re-projects
     *                    the existing pose onto {@code modelToWorld}.
     */
    public void update(double timeTicks, VanillaModelData vanilla,
                       org.joml.Matrix4f modelToWorld, double physicsTime, boolean advance) {
        if (advance) {
            double dt = Double.isNaN(lastTick) ? 0 : timeTicks - lastTick;
            if (dt < 0) {
                dt = 0;
            }
            lastTick = timeTicks;
            updateTicks++;
            if (!animations.isEmpty()) {
                // Blockbench/Figura animation times are in seconds.
                animationPlayer.tick(dt / 20.0);
            }
        }
        physics.update(root, vanilla, physicsTime, modelToWorld, advance);
    }

    // ------------------------------------------------------------------
    //  tuning bounds
    // ------------------------------------------------------------------

    /**
     * Bounds of the visible geometry in avatar space, captured after physics
     * has produced at least one settled frame. Used as the pivot for
     * interactive body-part scaling so the top of the mesh stays put.
     *
     * <p>Returns {@code null} until the model has updated a couple of times or
     * when nothing visible exists. {@link #invalidateTuningBounds()} lets a
     * caller recompute it after changing the model.</p>
     */
    @Nullable
    public Bounds tuningBounds() {
        if (tuningBounds == null && updateTicks >= 2) {
            tuningBounds = visibleBounds();
        }
        return tuningBounds;
    }

    /** Drops the cached tuning bounds so the next render recomputes them. */
    public void invalidateTuningBounds() {
        tuningBounds = null;
        updateTicks = 0;
    }

    @Nullable
    private Bounds visibleBounds() {
        Bounds bounds = new Bounds();
        collectVisibleBounds(root, new Matrix4f(), bounds);
        return bounds.isEmpty() ? null : bounds;
    }

    private static void collectVisibleBounds(FiguraModelPart part, Matrix4f parentWorld, Bounds out) {
        if (!part.customization.visible) {
            return;
        }
        part.customization.recalculate();
        Matrix4f world = new Matrix4f(parentWorld).mul(part.customization.positionMatrix);
        for (List<Vertex> list : part.vertices.values()) {
            if (list == null) {
                continue;
            }
            for (Vertex v : list) {
                Vector3f p = world.transformPosition(v.x, v.y, v.z, new Vector3f());
                out.include(p.x, p.y, p.z);
            }
        }
        for (FiguraModelPart child : part.children) {
            collectVisibleBounds(child, world, out);
        }
    }

    /** Immutable visible-geometry bounds plus the centre of the top edge. */
    public static final class Bounds {
        private float minX = Float.POSITIVE_INFINITY;
        private float minY = Float.POSITIVE_INFINITY;
        private float minZ = Float.POSITIVE_INFINITY;
        private float maxX = Float.NEGATIVE_INFINITY;
        private float maxY = Float.NEGATIVE_INFINITY;
        private float maxZ = Float.NEGATIVE_INFINITY;
        /** Average x/z of every vertex on the highest row, for the scale pivot. */
        private float topXSum;
        private float topZSum;
        private int topCount;

        private void include(float x, float y, float z) {
            boolean newTop = topCount == 0 || y > maxY + 1.0e-3f;
            boolean sameTop = topCount > 0 && Math.abs(y - maxY) <= 1.0e-3f;
            minX = Math.min(minX, x);
            minY = Math.min(minY, y);
            minZ = Math.min(minZ, z);
            maxX = Math.max(maxX, x);
            maxY = Math.max(maxY, y);
            maxZ = Math.max(maxZ, z);
            if (newTop) {
                topXSum = x;
                topZSum = z;
                topCount = 1;
            } else if (sameTop) {
                topXSum += x;
                topZSum += z;
                topCount++;
            }
        }

        private boolean isEmpty() {
            return topCount == 0 || minX > maxX;
        }

        public float centerX() {
            return (minX + maxX) * 0.5f;
        }

        public float centerZ() {
            return (minZ + maxZ) * 0.5f;
        }

        public float topX() {
            return topCount == 0 ? centerX() : topXSum / topCount;
        }

        public float topY() {
            return maxY;
        }

        public float topZ() {
            return topCount == 0 ? centerZ() : topZSum / topCount;
        }

        public float minZ() {
            return minZ;
        }

        public float maxZ() {
            return maxZ;
        }
    }

    // ------------------------------------------------------------------
    //  rendering
    // ------------------------------------------------------------------

    public void render(PoseStack pose, MultiBufferSource buffers, int light, int overlay, float alpha,
                       VanillaModelData vanilla) {
        render(pose, buffers, light, overlay, alpha, vanilla, 0xFFFFFF, null);
    }

    /**
     * @param tintColor  RGB tint applied to matching parts (0xFFFFFF = no tint)
     * @param tintFilter case-insensitive substring matched against part and
     *                   texture names (e.g. {@code "hair"}); null disables tinting
     */
    public void render(PoseStack pose, MultiBufferSource buffers, int light, int overlay, float alpha,
                       VanillaModelData vanilla, int tintColor, String tintFilter) {
        render(pose, buffers, light, overlay, alpha, vanilla, tintColor, tintFilter, null);
    }

    /**
     * Same as {@link #render(PoseStack, MultiBufferSource, int, int, float,
     * VanillaModelData, int, String)}, with optional per-layer clipping.
     *
     * <p>The clip plane is expressed in avatar space (Blockbench pixels) and is
     * applied to the geometry itself, so the hidden part is never submitted to
     * the GPU.</p>
     */
    public void render(PoseStack pose, MultiBufferSource buffers, int light, int overlay, float alpha,
                       VanillaModelData vanilla, int tintColor, String tintFilter,
                       @Nullable FiguraRenderOptions options) {
        pose.pushPose();
        // Compensate for the vanilla model pose: LivingEntityRenderer has already
        // applied scale(-1,-1,1) and translate(0,-1.501,0).
        pose.translate(0f, 1.5f, 0f);
        pose.mulPose(new org.joml.Quaternionf().rotateZ((float) Math.PI));
        pose.scale(1f / 16f, 1f / 16f, 1f / 16f);

        Vector4f clipPlane = options == null ? null : options.clipPlane();
        // Inverse of the pose before any part transform. Multiplying the final
        // part pose by this maps a vertex back into avatar space, which is where
        // the clip plane lives.
        Matrix4f clipToAvatar = clipPlane == null
                ? null : new Matrix4f(pose.last().pose()).invert();

        // A null type means "choose per texture": opaque textures use cutout,
        // only semi-transparent ones use blending.
        RenderContext ctx = new RenderContext(null, light, overlay, alpha,
                tintColor, tintFilter, clipPlane, clipToAvatar);
        renderPart(root, pose, buffers, ctx, vanilla);

        pose.popPose();
    }

    private void renderPart(FiguraModelPart part, PoseStack pose, MultiBufferSource buffers,
                            RenderContext inherited, VanillaModelData vanilla) {
        if (!part.customization.visible) {
            return;
        }

        part.applyVanillaTransforms(vanilla);
        part.customization.recalculate();

        RenderTypes type = part.customization.primaryRenderType != null
                ? part.customization.primaryRenderType : inherited.type;
        float alpha = part.customization.alpha != null
                ? inherited.alpha * part.customization.alpha : inherited.alpha;
        int light = part.customization.light != null ? part.customization.light : inherited.light;
        int overlay = part.customization.overlay != null ? part.customization.overlay : inherited.overlay;
        RenderContext ctx = new RenderContext(type, light, overlay, alpha,
                inherited.tintColor, inherited.tintFilter,
                inherited.clipPlane, inherited.clipToAvatar);

        pose.pushPose();
        part.customization.applyToStack(pose);

        // Part-local -> avatar space, including the tuning transform. Only
        // needed when a clip plane is active.
        Matrix4f toAvatar = ctx.clipPlane == null || ctx.clipToAvatar == null
                ? null : new Matrix4f(ctx.clipToAvatar).mul(pose.last().pose());

        for (Map.Entry<Integer, List<Vertex>> entry : part.vertices.entrySet()) {
            int index = entry.getKey();
            if (index < 0 || index >= part.textures.size()) {
                continue;
            }
            FiguraTextureSet set = part.textures.get(index);
            if (set == null || set.getPrimary() == null) {
                continue;
            }
            List<Vertex> vertices = entry.getValue();
            if (vertices == null || vertices.isEmpty()) {
                continue;
            }
            FiguraTexture texture = set.getPrimary();
            RenderTypes setType = type != null ? type
                    : (ctx.alpha < 0.999f || set.isSemiTransparent()
                    ? RenderTypes.TRANSLUCENT : RenderTypes.CUTOUT);
            RenderType renderType = setType.get(texture.getLocation());
            if (renderType == null) {
                continue;
            }
            VertexConsumer consumer = buffers.getBuffer(renderType);
            float invW = 1f / Math.max(1, texture.getWidth());
            float invH = 1f / Math.max(1, texture.getHeight());
            int color = packColor(part.customization, ctx.alpha,
                    matchesTint(part.name, set.getBaseName(), ctx.tintFilter) ? ctx.tintColor : 0xFFFFFF);
            int a = (color >>> 24) & 0xFF;
            int r = (color >> 16) & 0xFF;
            int g = (color >> 8) & 0xFF;
            int b = color & 0xFF;

            for (int i = 0; i + 3 < vertices.size(); i += 4) {
                if (toAvatar != null) {
                    emitClippedQuad(consumer, pose.last(), vertices, i, toAvatar,
                            ctx.clipPlane, r, g, b, a, invW, invH, ctx.overlay, ctx.light);
                    continue;
                }
                // Vertices are stored 4 per quad. Emit in the stored order.
                for (int j = 0; j < 4; j++) {
                    emitVertex(consumer, pose.last(), vertices.get(i + j),
                            r, g, b, a, invW, invH, ctx.overlay, ctx.light);
                }
            }
        }

        for (FiguraModelPart child : part.children) {
            renderPart(child, pose, buffers, ctx, vanilla);
        }

        pose.popPose();
        part.resetVanillaTransforms();
    }

    private static void emitVertex(VertexConsumer consumer, PoseStack.Pose pose, Vertex v,
                                   int r, int g, int b, int a,
                                   float invW, float invH, int overlay, int light) {
        consumer.addVertex(pose, v.x, v.y, v.z)
                .setColor(r, g, b, a)
                .setUv(v.u * invW, v.v * invH)
                .setOverlay(overlay)
                .setLight(light)
                .setNormal(pose, v.nx, v.ny, v.nz);
    }

    /**
     * Clips one stored quad against the avatar-space plane and emits the
     * resulting polygon as triangles. The plane distance is affine in local
     * space, so ordinary edge interpolation keeps positions, UVs and normals
     * consistent with the original mesh.
     */
    private static void emitClippedQuad(VertexConsumer consumer, PoseStack.Pose pose,
                                        List<Vertex> vertices, int start, Matrix4f toAvatar,
                                        Vector4f plane, int r, int g, int b, int a,
                                        float invW, float invH, int overlay, int light) {
        Vertex[] quad = {vertices.get(start), vertices.get(start + 1),
                vertices.get(start + 2), vertices.get(start + 3)};
        float[] distance = new float[4];
        boolean allInside = true;
        boolean allOutside = true;
        Vector3f scratch = new Vector3f();
        for (int i = 0; i < 4; i++) {
            Vertex v = quad[i];
            toAvatar.transformPosition(v.x, v.y, v.z, scratch);
            float d = plane.x * scratch.x + plane.y * scratch.y + plane.z * scratch.z - plane.w;
            distance[i] = d;
            allInside &= d >= 0f;
            allOutside &= d < 0f;
        }
        if (allOutside) {
            return;
        }
        if (allInside) {
            for (Vertex v : quad) {
                emitVertex(consumer, pose, v, r, g, b, a, invW, invH, overlay, light);
            }
            return;
        }

        List<Vertex> clipped = new ArrayList<>(5);
        for (int i = 0; i < 4; i++) {
            int next = (i + 1) & 3;
            Vertex aVertex = quad[i];
            Vertex bVertex = quad[next];
            float da = distance[i];
            float db = distance[next];
            if (da >= 0f) {
                clipped.add(aVertex);
            }
            if ((da >= 0f) != (db >= 0f)) {
                float t = da / (da - db);
                clipped.add(lerpVertex(aVertex, bVertex, t));
            }
        }
        if (clipped.size() < 3) {
            return;
        }
        // QUADS render type: a triangle is written as a quad with its last
        // vertex duplicated (the second triangle is degenerate).
        for (int i = 1; i + 1 < clipped.size(); i++) {
            emitVertex(consumer, pose, clipped.get(0), r, g, b, a, invW, invH, overlay, light);
            emitVertex(consumer, pose, clipped.get(i), r, g, b, a, invW, invH, overlay, light);
            emitVertex(consumer, pose, clipped.get(i + 1), r, g, b, a, invW, invH, overlay, light);
            emitVertex(consumer, pose, clipped.get(i + 1), r, g, b, a, invW, invH, overlay, light);
        }
    }

    private static Vertex lerpVertex(Vertex a, Vertex b, float t) {
        float nx = a.nx + (b.nx - a.nx) * t;
        float ny = a.ny + (b.ny - a.ny) * t;
        float nz = a.nz + (b.nz - a.nz) * t;
        float length = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (length > 1.0e-6f) {
            nx /= length;
            ny /= length;
            nz /= length;
        }
        return new Vertex(
                a.x + (b.x - a.x) * t,
                a.y + (b.y - a.y) * t,
                a.z + (b.z - a.z) * t,
                a.u + (b.u - a.u) * t,
                a.v + (b.v - a.v) * t,
                nx, ny, nz);
    }

    private static int packColor(org.gradezk.gce.figura.model.PartCustomization customization, float alpha,
                                 int tint) {
        float r = clamp01(customization.color.x) * (((tint >> 16) & 0xFF) / 255f);
        float g = clamp01(customization.color.y) * (((tint >> 8) & 0xFF) / 255f);
        float b = clamp01(customization.color.z) * ((tint & 0xFF) / 255f);
        int a = Math.round(clamp01(alpha) * 255f);
        return (a << 24)
                | (Math.round(clamp01(r) * 255f) << 16)
                | (Math.round(clamp01(g) * 255f) << 8)
                | Math.round(clamp01(b) * 255f);
    }

    /**
     * A part is tinted when its name or the texture material it is currently
     * drawing contains the filter. Materials containing {@code "band"} are
     * excluded so accessories such as a hairband keep their own colours.
     */
    private static boolean matchesTint(String partName, String textureName, String filter) {
        if (filter == null || filter.isBlank()) {
            return false;
        }
        String needle = filter.toLowerCase(java.util.Locale.ROOT);
        if ("*".equals(needle)) {
            return true;
        }
        String part = partName == null ? "" : partName.toLowerCase(java.util.Locale.ROOT);
        String texture = textureName == null ? "" : textureName.toLowerCase(java.util.Locale.ROOT);
        // Accessories such as a hairband keep their own colours.
        if (part.contains("band") || texture.contains("band")) {
            return false;
        }
        return part.contains(needle) || texture.contains(needle);
    }

    private static float clamp01(float value) {
        return Math.max(0f, Math.min(1f, value));
    }

    private static final class RenderContext {
        final RenderTypes type;
        final int light;
        final int overlay;
        final float alpha;
        final int tintColor;
        final String tintFilter;
        final Vector4f clipPlane;
        final Matrix4f clipToAvatar;

        RenderContext(RenderTypes type, int light, int overlay, float alpha,
                      int tintColor, String tintFilter,
                      Vector4f clipPlane, Matrix4f clipToAvatar) {
            this.type = type;
            this.light = light;
            this.overlay = overlay;
            this.alpha = alpha;
            this.tintColor = tintColor;
            this.tintFilter = tintFilter;
            this.clipPlane = clipPlane;
            this.clipToAvatar = clipToAvatar;
        }
    }
}
