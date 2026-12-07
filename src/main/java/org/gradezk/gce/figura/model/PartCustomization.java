package org.gradezk.gce.figura.model;

import com.mojang.blaze3d.vertex.PoseStack;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Per-part transform state. This is a direct port of Figura's
 * {@code PartCustomization}, using JOML matrices instead of Figura's own math
 * types.
 *
 * <p>The transform is built in the same order as Figura:
 * {@code T(pos + pivot) * R * S * T(-pivot)}. Rotation order differs for meshes
 * (XYZ) and cubes/groups (ZYX), which is a Blockbench quirk.</p>
 */
public class PartCustomization {

    public enum PartType {MESH, CUBE, GROUP}

    public PartType partType = PartType.GROUP;

    public final Matrix4f positionMatrix = new Matrix4f();
    public final Matrix3f normalMatrix = new Matrix3f();

    public boolean needsMatrixRecalculation = true;
    public boolean visible = true;
    public Boolean vanillaVisible = null;

    public final Vector3f position = new Vector3f();
    public final Vector3f rotation = new Vector3f();
    public final Vector3f scale = new Vector3f(1, 1, 1);
    public final Vector3f pivot = new Vector3f();

    public final Vector3f offsetPivot = new Vector3f();
    public final Vector3f offsetPos = new Vector3f();
    public final Vector3f offsetRot = new Vector3f();
    public final Vector3f offsetScale = new Vector3f(1, 1, 1);

    public final Vector3f animPos = new Vector3f();
    public final Vector3f animRot = new Vector3f();
    public final Vector3f animScale = new Vector3f(1, 1, 1);

    public final Vector3f stackScale = new Vector3f(1, 1, 1);
    public final Vector3f color = new Vector3f(1, 1, 1);
    public final Vector3f color2 = new Vector3f(1, 1, 1);
    public Float alpha = null;
    public Integer light = null;
    public Integer overlay = null;

    public RenderTypes primaryRenderType = null;
    public RenderTypes secondaryRenderType = null;

    private Matrix4f overrideMatrix = null;
    private Matrix3f overrideNormal = null;

    // Scratch objects reused by recalculate(). Every part is recalculated at
    // least twice per frame (physics pass + render pass), so allocating here
    // used to create hundreds of thousands of short-lived objects per frame in
    // scenes with many avatars.
    private final Matrix4f scratchRot = new Matrix4f();
    private final Matrix4f scratchMatrix = new Matrix4f();
    private final Matrix3f scratchNormal = new Matrix3f();

    // Rotation/scale caches: the same part is recalculated several times per
    // frame (body colliders: pre-solve, physics tree, render) with identical
    // angles. Skipping the trig and cbrt on the repeats is a noticeable saving.
    private PartType cachedRotationType;
    private float cachedRotX, cachedRotY, cachedRotZ;
    private boolean rotationCacheValid;
    private float cachedScaleX, cachedScaleY, cachedScaleZ;
    private float cachedNormalX, cachedNormalY, cachedNormalZ;
    private boolean normalCacheValid;

    // ------------------------------------------------------------------
    //  matrix calculation
    // ------------------------------------------------------------------

    public void recalculate() {
        if (!needsMatrixRecalculation) {
            return;
        }

        if (overrideMatrix != null) {
            positionMatrix.set(overrideMatrix);
            if (overrideNormal != null) {
                normalMatrix.set(overrideNormal);
            }
            needsMatrixRecalculation = false;
            return;
        }

        float sx = offsetScale.x * scale.x * animScale.x;
        float sy = offsetScale.y * scale.y * animScale.y;
        float sz = offsetScale.z * scale.z * animScale.z;

        float rx = rotation.x + offsetRot.x + animRot.x;
        float ry = rotation.y + offsetRot.y + animRot.y;
        float rz = rotation.z + offsetRot.z + animRot.z;

        // T(pivot + pos) * R * S * T(-pivot - offsetPivot + offsetPos)
        float tx1 = offsetPos.x - pivot.x - offsetPivot.x;
        float ty1 = offsetPos.y - pivot.y - offsetPivot.y;
        float tz1 = offsetPos.z - pivot.z - offsetPivot.z;

        float tx2 = position.x + animPos.x + pivot.x + offsetPivot.x;
        float ty2 = position.y + animPos.y + pivot.y + offsetPivot.y;
        float tz2 = position.z + animPos.z + pivot.z + offsetPivot.z;

        Matrix4f rot = scratchRot;
        if (!rotationCacheValid || cachedRotationType != partType
                || cachedRotX != rx || cachedRotY != ry || cachedRotZ != rz) {
            rotationMatrix(partType, rx, ry, rz, rot);
            cachedRotationType = partType;
            cachedRotX = rx;
            cachedRotY = ry;
            cachedRotZ = rz;
            rotationCacheValid = true;
        }

        Matrix4f m = scratchMatrix;
        m.identity();
        m.translate(tx2, ty2, tz2);
        m.mul(rot);
        m.scale(sx, sy, sz);
        m.translate(tx1, ty1, tz1);

        positionMatrix.set(m);

        // Normal matrix: inverse-transpose of the linear portion. Figura
        // approximates it with a uniform-preserving scale followed by the same
        // rotation, which is equivalent for uniform/non-uniform scale.
        float nx;
        float ny;
        float nz;
        if (!normalCacheValid || cachedScaleX != sx || cachedScaleY != sy || cachedScaleZ != sz) {
            float c = (float) Math.cbrt((double) sx * sy * sz);
            nx = c == 0 && sx == 0 ? 1 : (sx == 0 ? 0 : c / sx);
            ny = c == 0 && sy == 0 ? 1 : (sy == 0 ? 0 : c / sy);
            nz = c == 0 && sz == 0 ? 1 : (sz == 0 ? 0 : c / sz);
            cachedScaleX = sx;
            cachedScaleY = sy;
            cachedScaleZ = sz;
            cachedNormalX = nx;
            cachedNormalY = ny;
            cachedNormalZ = nz;
            normalCacheValid = true;
        } else {
            nx = cachedNormalX;
            ny = cachedNormalY;
            nz = cachedNormalZ;
        }

        Matrix3f n = scratchNormal.set(rot);
        n.scale(nx, ny, nz);
        normalMatrix.set(n);

        needsMatrixRecalculation = false;
    }

    public static Matrix4f rotationMatrix(PartType type, float xDeg, float yDeg, float zDeg) {
        return rotationMatrix(type, xDeg, yDeg, zDeg, new Matrix4f());
    }

    /**
     * Writes the rotation matrix into {@code dest} instead of allocating one.
     */
    public static Matrix4f rotationMatrix(PartType type, float xDeg, float yDeg, float zDeg,
                                          Matrix4f dest) {
        float x = (float) Math.toRadians(xDeg);
        float y = (float) Math.toRadians(yDeg);
        float z = (float) Math.toRadians(zDeg);
        dest.identity();
        if (type == PartType.MESH) {
            // Blockbench meshes rotate in XYZ order.
            return dest.rotateX(x).rotateY(y).rotateZ(z);
        }
        // Cubes and groups use ZYX order (Z * Y * X).
        return dest.rotateZ(z).rotateY(y).rotateX(x);
    }

    /** Multiplies the transform into the supplied pose (and its normal matrix). */
    public void applyToStack(PoseStack stack) {
        stack.last().pose().mul(positionMatrix);
        stack.last().normal().mul(normalMatrix);
    }

    public void setMatrix(Matrix4f matrix) {
        // Reuse the override objects: this runs for every direct child of a
        // physbone every frame, and used to allocate two matrices per child.
        if (this.overrideMatrix == null) {
            this.overrideMatrix = new Matrix4f();
        }
        if (this.overrideNormal == null) {
            this.overrideNormal = new Matrix3f();
        }
        this.overrideMatrix.set(matrix);
        this.overrideNormal.set(matrix).invert().transpose();
        this.positionMatrix.set(this.overrideMatrix);
        this.normalMatrix.set(this.overrideNormal);
        this.needsMatrixRecalculation = false;
    }

    public void clearMatrixOverride() {
        this.overrideMatrix = null;
        this.overrideNormal = null;
        this.needsMatrixRecalculation = true;
    }

    public boolean hasMatrixOverride() {
        return overrideMatrix != null;
    }

    // ------------------------------------------------------------------
    //  setters / getters (mark the matrix dirty)
    // ------------------------------------------------------------------

    public void setPos(float x, float y, float z) {
        position.set(x, y, z);
        needsMatrixRecalculation = true;
    }

    public void setRot(float x, float y, float z) {
        rotation.set(x, y, z);
        needsMatrixRecalculation = true;
    }

    public void setScale(float x, float y, float z) {
        scale.set(x, y, z);
        needsMatrixRecalculation = true;
    }

    public void setPivot(float x, float y, float z) {
        pivot.set(x, y, z);
        needsMatrixRecalculation = true;
    }

    public void addOffsetPivot(float x, float y, float z) {
        offsetPivot.add(x, y, z);
        needsMatrixRecalculation = true;
    }

    public void offsetPivot(float x, float y, float z) {
        offsetPivot.set(x, y, z);
        needsMatrixRecalculation = true;
    }

    public void addOffsetPos(float x, float y, float z) {
        offsetPos.add(x, y, z);
        needsMatrixRecalculation = true;
    }

    public void offsetPos(float x, float y, float z) {
        offsetPos.set(x, y, z);
        needsMatrixRecalculation = true;
    }

    public void addOffsetRot(float x, float y, float z) {
        offsetRot.add(x, y, z);
        needsMatrixRecalculation = true;
    }

    public void offsetRot(float x, float y, float z) {
        offsetRot.set(x, y, z);
        needsMatrixRecalculation = true;
    }

    public void offsetScale(float x, float y, float z) {
        offsetScale.set(x, y, z);
        needsMatrixRecalculation = true;
    }

    public void setAnimPos(float x, float y, float z) {
        animPos.set(x, y, z);
        needsMatrixRecalculation = true;
    }

    public void setAnimRot(float x, float y, float z) {
        animRot.set(x, y, z);
        needsMatrixRecalculation = true;
    }

    public void setAnimScale(float x, float y, float z) {
        animScale.set(x, y, z);
        needsMatrixRecalculation = true;
    }

    public void copyTo(PartCustomization target) {
        target.partType = partType;
        target.positionMatrix.set(positionMatrix);
        target.normalMatrix.set(normalMatrix);
        target.position.set(position);
        target.rotation.set(rotation);
        target.scale.set(scale);
        target.pivot.set(pivot);
        target.offsetPivot.set(offsetPivot);
        target.offsetPos.set(offsetPos);
        target.offsetRot.set(offsetRot);
        target.offsetScale.set(offsetScale);
        target.animPos.set(animPos);
        target.animRot.set(animRot);
        target.animScale.set(animScale);
        target.stackScale.set(stackScale);
        target.color.set(color);
        target.color2.set(color2);
        target.alpha = alpha;
        target.light = light;
        target.overlay = overlay;
        target.needsMatrixRecalculation = needsMatrixRecalculation;
        target.visible = visible;
        target.vanillaVisible = vanillaVisible;
        target.primaryRenderType = primaryRenderType;
        target.secondaryRenderType = secondaryRenderType;
        target.overrideMatrix = overrideMatrix == null ? null : new Matrix4f(overrideMatrix);
        target.overrideNormal = overrideNormal == null ? null : new Matrix3f(overrideNormal);
    }
}
