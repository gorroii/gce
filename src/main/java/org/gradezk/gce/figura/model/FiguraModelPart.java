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

    /** True when this part came from a Blockbench cube element. */
    public boolean isCube;
    /** Full cube bounds in model space (inflate already applied). */
    public final Vector3f cubeFrom = new Vector3f();
    public final Vector3f cubeTo = new Vector3f();
    /** Which cube faces exist (have a usable texture): n, s, e, w, u, d. */
    public final boolean[] cubeFaces = new boolean[6];

    private Vector3f savedOffsetPivot;
    private Vector3f savedOffsetPos;
    private Vector3f savedOffsetRot;
    private Vector3f savedOffsetScale;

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

        savedOffsetPivot = new Vector3f(customization.offsetPivot);
        savedOffsetPos = new Vector3f(customization.offsetPos);
        savedOffsetRot = new Vector3f(customization.offsetRot);
        savedOffsetScale = new Vector3f(customization.offsetScale);

        customization.vanillaVisible = partData.visible;

        Vector3f defaultPivot = new Vector3f(
                parentType.offsetX - partData.pos.x,
                parentType.offsetY - partData.pos.y,
                parentType.offsetZ - partData.pos.z);

        Vector3f newScale = new Vector3f(partData.scale).mul(customization.offsetScale);
        defaultPivot.mul(newScale);
        customization.offsetScale(newScale.x, newScale.y, newScale.z);

        customization.addOffsetPivot(defaultPivot.x, defaultPivot.y, defaultPivot.z);
        customization.addOffsetPos(defaultPivot.x, defaultPivot.y, defaultPivot.z);
        customization.addOffsetRot(partData.rot.x, partData.rot.y, partData.rot.z);
    }

    public void resetVanillaTransforms() {
        if (savedOffsetPivot == null) {
            return;
        }
        customization.offsetPivot.set(savedOffsetPivot);
        customization.offsetPos.set(savedOffsetPos);
        customization.offsetRot.set(savedOffsetRot);
        customization.offsetScale.set(savedOffsetScale);
        customization.vanillaVisible = null;
        customization.needsMatrixRecalculation = true;
        savedOffsetPivot = null;
        savedOffsetPos = null;
        savedOffsetRot = null;
        savedOffsetScale = null;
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
