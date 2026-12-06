package org.gradezk.gce.figura.parsers;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.gradezk.gce.figura.animation.AnimationPlayer;
import org.gradezk.gce.figura.animation.FiguraAnimation;
import org.gradezk.gce.figura.model.FiguraModelPart;
import org.gradezk.gce.figura.model.FiguraTexture;
import org.gradezk.gce.figura.model.FiguraTextureSet;
import org.gradezk.gce.figura.model.RenderTypes;
import org.gradezk.gce.figura.model.VanillaModelData;
import org.gradezk.gce.figura.model.Vertex;
import org.gradezk.gce.figura.physics.PhysBoneManager;
import org.joml.Vector3f;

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
        double dt = Double.isNaN(lastTick) ? 0 : timeTicks - lastTick;
        if (dt < 0) {
            dt = 0;
        }
        lastTick = timeTicks;
        if (!animations.isEmpty()) {
            // Blockbench/Figura animation times are in seconds.
            animationPlayer.tick(dt / 20.0);
        }
        physics.update(root, vanilla, timeTicks, modelToWorld);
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
        pose.pushPose();
        // Compensate for the vanilla model pose: LivingEntityRenderer has already
        // applied scale(-1,-1,1) and translate(0,-1.501,0).
        pose.translate(0f, 1.5f, 0f);
        pose.mulPose(new org.joml.Quaternionf().rotateZ((float) Math.PI));
        pose.scale(1f / 16f, 1f / 16f, 1f / 16f);

        // A null type means "choose per texture": opaque textures use cutout,
        // only semi-transparent ones use blending.
        RenderContext ctx = new RenderContext(null, light, overlay, alpha,
                tintColor, tintFilter);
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
                inherited.tintColor, inherited.tintFilter);

        pose.pushPose();
        part.customization.applyToStack(pose);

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
                // Vertices are stored 4 per quad. Emit in the stored order.
                for (int j = 0; j < 4; j++) {
                    Vertex v = vertices.get(i + j);
                    consumer.addVertex(pose.last(), v.x, v.y, v.z)
                            .setColor(r, g, b, a)
                            .setUv(v.u * invW, v.v * invH)
                            .setOverlay(ctx.overlay)
                            .setLight(ctx.light)
                            .setNormal(pose.last(), v.nx, v.ny, v.nz);
                }
            }
        }

        for (FiguraModelPart child : part.children) {
            renderPart(child, pose, buffers, ctx, vanilla);
        }

        pose.popPose();
        part.resetVanillaTransforms();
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

        RenderContext(RenderTypes type, int light, int overlay, float alpha,
                      int tintColor, String tintFilter) {
            this.type = type;
            this.light = light;
            this.overlay = overlay;
            this.alpha = alpha;
            this.tintColor = tintColor;
            this.tintFilter = tintFilter;
        }
    }
}
