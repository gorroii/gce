package org.gradezk.gce.figura.model;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** One node of a Figura/Blockbench model tree. */
public final class FiguraModelPart {

    public final String name;
    public final PartCustomization customization;
    public ParentType parentType = ParentType.None;

    public FiguraModelPart parent;
    public final List<FiguraModelPart> children = new ArrayList<>();

    /** Blockbench group UUID, used to resolve animation targets. */
    public String uuid;

    /** Vertices grouped by texture-set index. */
    public final Map<Integer, List<Vertex>> vertices = new HashMap<>();
    /** Number of faces per texture-set index (parallel to {@link #textures}). */
    public final List<Integer> facesByTexture = new ArrayList<>();
    /** Texture sets referenced by this part, indexed like {@link #facesByTexture}. */
    public final List<FiguraTextureSet> textures = new ArrayList<>();

    /** Cached transform from this part's local space into physics space (blocks). */
    public final Matrix4f worldMatrix = new Matrix4f();

    /**
     * True when this part is a bone, a collider, or an ancestor of one. The
     * physics pass only refreshes world matrices for these parts; the render
     * pass builds its own pose stack for everything else, so skipping the rest
     * cannot change what is drawn.
     */
    public boolean physicsRelevant;

    /** True when this part came from a Blockbench cube element. */
    public boolean isCube;
    /** Full cube bounds in model space (inflate already applied). */
    public final Vector3f cubeFrom = new Vector3f();
    public final Vector3f cubeTo = new Vector3f();
    /** Which cube faces exist (have a usable texture): n, s, e, w, u, d. */
    public final boolean[] cubeFaces = new boolean[6];

    private final Vector3f savedOffsetPivot = new Vector3f();
    private final Vector3f savedOffsetPos = new Vector3f();
    private final Vector3f savedOffsetRot = new Vector3f();
    private final Vector3f savedOffsetScale = new Vector3f();
    private boolean vanillaTransformsApplied;

    public FiguraModelPart(String name, PartCustomization customization) {
        this.name = name;
        this.customization = customization;
    }

    public void addChild(FiguraModelPart child) {
        child.parent = this;
        this.children.add(child);
    }

    public FiguraModelPart getChild(String name) {
        for (FiguraModelPart child : children) {
            if (child.name.equals(name)) {
                return child;
            }
        }
        return null;
    }

    public void applyVanillaTransforms(VanillaModelData data) {
        if (data == null || !parentType.hasVanillaPart) {
            return;
        }
        VanillaModelData.PartData partData = data.partMap.get(parentType);
        if (partData == null) {
            return;
        }

        savedOffsetPivot.set(customization.offsetPivot);
        savedOffsetPos.set(customization.offsetPos);
        savedOffsetRot.set(customization.offsetRot);
        savedOffsetScale.set(customization.offsetScale);
        vanillaTransformsApplied = true;

        customization.vanillaVisible = partData.visible;

        float dx = parentType.offsetX - partData.pos.x;
        float dy = parentType.offsetY - partData.pos.y;
        float dz = parentType.offsetZ - partData.pos.z;

        float sx = partData.scale.x * customization.offsetScale.x;
        float sy = partData.scale.y * customization.offsetScale.y;
        float sz = partData.scale.z * customization.offsetScale.z;

        customization.offsetScale(sx, sy, sz);

        float px = dx * sx;
        float py = dy * sy;
        float pz = dz * sz;
        customization.addOffsetPivot(px, py, pz);
        customization.addOffsetPos(px, py, pz);
        customization.addOffsetRot(partData.rot.x, partData.rot.y, partData.rot.z);
    }

    public void resetVanillaTransforms() {
        if (!vanillaTransformsApplied) {
            return;
        }
        customization.offsetPivot.set(savedOffsetPivot);
        customization.offsetPos.set(savedOffsetPos);
        customization.offsetRot.set(savedOffsetRot);
        customization.offsetScale.set(savedOffsetScale);
        customization.vanillaVisible = null;
        customization.needsMatrixRecalculation = true;
        vanillaTransformsApplied = false;
    }

    public boolean isChildOf(FiguraModelPart other) {
        FiguraModelPart p = parent;
        while (p != null) {
            if (p == other) {
                return true;
            }
            p = p.parent;
        }
        return false;
    }

    public void collect(List<FiguraModelPart> out) {
        out.add(this);
        for (FiguraModelPart child : children) {
            child.collect(out);
        }
    }

    @Override
    public String toString() {
        return name + " (ModelPart)";
    }
}
