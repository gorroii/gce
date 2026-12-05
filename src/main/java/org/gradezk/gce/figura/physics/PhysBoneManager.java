package org.gradezk.gce.figura.physics;

import org.gradezk.gce.figura.model.FiguraModelPart;
import org.gradezk.gce.figura.model.VanillaModelData;
import org.gradezk.gce.figura.model.Vertex;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Java port of PhysboneAPI 2.2's automatic generation and simulation.
 *
 * <p>Bones are discovered from part names starting with {@code PhysBone} /
 * {@code physBone} (and the {@code PhysBoob} preset), exactly like the Lua
 * script. {@code BoneEnd*} children supply length and rest direction, and
 * {@code springForce*} children supply the spring parameters. Parts named
 * {@code collider*} become collision volumes.</p>
 */
public final class PhysBoneManager {

    private static final float WORLD_SCALE = 1.0666666667f;

    private final List<PhysBone> bones = new ArrayList<>();
    private final List<PhysBoneCollider> colliders = new ArrayList<>();
    private final Map<FiguraModelPart, PhysBone> boneByPart = new HashMap<>();
    private final Map<String, PhysBoneConfig> configByPart = new HashMap<>();

    // PhysboneAPI keeps a short history of render deltas and deliberately uses
    // older ones for velocity/integration (see RENDER + POST_RENDER in the Lua).
    private double lastestDeltaTime = 1.0;
    private double lasterDeltaTime = 1.0;
    private double lastDeltaTime = 1.0;
    private double lastDelta = Double.NaN;

    public List<PhysBone> getBones() {
        return bones;
    }

    public List<PhysBoneCollider> getColliders() {
        return colliders;
    }

    // ------------------------------------------------------------------
    //  discovery
    // ------------------------------------------------------------------

    public static PhysBoneManager scan(FiguraModelPart root) {
        return scan(root, java.util.Collections.emptyList());
    }

    public static PhysBoneManager scan(FiguraModelPart root, List<PhysBoneConfig> configs) {
        PhysBoneManager manager = new PhysBoneManager();
        if (configs != null) {
            for (PhysBoneConfig config : configs) {
                if (config != null && config.part != null) {
                    manager.configByPart.put(config.part, config);
                }
            }
        }
        manager.scanPart(root);
        return manager;
    }

    private void scanPart(FiguraModelPart part) {
        String name = part.name == null ? "" : part.name;

        if (isCollider(name)) {
            createCollider(part);
        }

        PhysBoneConfig config = configByPart.get(name);
        PhysBonePreset preset = presetFor(name);
        if (preset == null && config != null && config.create) {
            preset = presetByName(config.preset);
        }
        if (preset != null) {
            PhysBone bone = createBone(part, preset);
            if (config != null) {
                applyConfig(bone, config);
            }
        }

        for (FiguraModelPart child : part.children) {
            scanPart(child);
        }
    }

    private static PhysBonePreset presetByName(String name) {
        if (name != null && name.toLowerCase(Locale.ROOT).startsWith("physboob")) {
            return PhysBonePreset.boob();
        }
        return PhysBonePreset.standard();
    }

    private static void applyConfig(PhysBone bone, PhysBoneConfig config) {
        for (Map.Entry<String, float[]> entry : config.values.entrySet()) {
            String key = entry.getKey().toLowerCase(Locale.ROOT);
            float[] v = entry.getValue();
            if (v == null || v.length == 0) {
                continue;
            }
            switch (key) {
                case "mass" -> bone.mass = v[0];
                case "length" -> bone.length = v[0];
                case "gravity" -> bone.gravity = v[0];
                case "airresistance" -> bone.airResistance = v[0];
                case "simspeed" -> bone.simSpeed = v[0];
                case "springforce" -> bone.springForce = v[0];
                case "rollmod" -> bone.rollMod = v[0];
                case "nodestart" -> bone.nodeStart = v[0];
                case "nodeend" -> bone.nodeEnd = v[0];
                case "nodedensity" -> bone.nodeDensity = v[0];
                case "noderadius" -> bone.nodeRadius = v[0];
                case "bounce" -> bone.bounce = v[0];
                case "equilibrium" -> setVec(bone.equilibrium, v);
                case "force" -> setVec(bone.force, v);
                case "rotmod" -> setVec(bone.rotMod, v);
                case "vecmod" -> setVec(bone.vecMod, v);
                default -> {
                    // Unknown setter: ignore, like an unavailable Lua method.
                }
            }
        }
    }

    private static void setVec(Vector3f target, float[] v) {
        target.set(v[0], v.length > 1 ? v[1] : v[0], v.length > 2 ? v[2] : v[0]);
    }

    private static boolean isCollider(String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        return lower.startsWith("collider");
    }

    private static PhysBonePreset presetFor(String name) {
        if (name.startsWith("PhysBoob") || name.startsWith("physBoob")) {
            return PhysBonePreset.boob();
        }
        if (name.startsWith("PhysBone") || name.startsWith("physBone")) {
            return PhysBonePreset.standard();
        }
        return null;
    }

    private PhysBone createBone(FiguraModelPart part, PhysBonePreset preset) {
        String id = part.name;
        for (PhysBone existing : bones) {
            if (existing.id.equals(id)) {
                id = id + bones.size();
                break;
            }
        }
        PhysBone bone = new PhysBone(id, part);
        bone.applyPreset(preset);

        Vector3f pivot = new Vector3f(part.customization.pivot);

        FiguraModelPart boneEnd = null;
        FiguraModelPart spring = null;
        for (FiguraModelPart child : part.children) {
            String childName = child.name == null ? "" : child.name.toLowerCase(Locale.ROOT);
            if (childName.startsWith("boneend")) {
                boneEnd = child;
            } else if (childName.startsWith("springforce")) {
                spring = child;
            }
        }

        // PhysboneAPI derives the segment length and rest orientation from the
        // BoneEnd child, exactly as written in the Lua target.
        if (boneEnd != null) {
            Vector3f childPos = new Vector3f(boneEnd.customization.pivot).sub(pivot);
            if (childPos.lengthSquared() > 1.0e-6f) {
                Vector3f dir = new Vector3f(childPos).normalize();
                Vector3f rotModVec = rotateAroundAxis(dir, new Vector3f(-1, 0, 0), 90f);
                float pitch = (float) Math.toDegrees(Math.asin(clamp(-rotModVec.y, -1f, 1f)));
                float yaw = (float) Math.toDegrees(Math.atan2(rotModVec.x, rotModVec.z));
                bone.rotMod.set(-pitch, 0, -yaw);
                bone.rollMod = boneEnd.customization.rotation.y;
                bone.length = childPos.length();
                bone.nodeEnd = bone.length;
            }
        }

        if (spring != null) {
            Vector3f childPos = new Vector3f(spring.customization.pivot).sub(pivot);
            if (childPos.lengthSquared() > 1.0e-6f) {
                bone.equilibrium.set(childPos).normalize();
                bone.springForce = spring.customization.rotation.y;
            }
        }

        // PhysboneAPI forces the bone's own rest rotation.
        part.customization.setRot(0, 90, 0);

        bones.add(bone);
        boneByPart.put(part, bone);
        return bone;
    }

    private void createCollider(FiguraModelPart part) {
        if (!part.isCube) {
            return;
        }
        PhysBoneCollider collider = new PhysBoneCollider(part.name, part);
        // PhysboneAPI derives the volume from the cube's from/to, not from the
        // rendered faces. Collider cubes often have only one textured face, so
        // vertex bounds would collapse to a plane.
        collider.offset.set(part.cubeTo).sub(part.customization.pivot);
        collider.size.set(part.cubeTo).sub(part.cubeFrom);
        boolean anyFace = false;
        for (int i = 0; i < 6; i++) {
            collider.faces[i] = part.cubeFaces[i];
            anyFace |= part.cubeFaces[i];
        }
        if (!anyFace) {
            // Keep the volume usable even if the model has no face textures.
            java.util.Arrays.fill(collider.faces, true);
        }
        // PhysboneAPI gives collider parts a fully transparent texture so they
        // are only collision volumes. Hide their geometry entirely.
        part.customization.visible = false;
        part.customization.alpha = 0f;
        colliders.add(collider);
    }

    // ------------------------------------------------------------------
    //  simulation
    // ------------------------------------------------------------------

    public void update(FiguraModelPart root, VanillaModelData vanilla, double timeTicks) {
        update(root, vanilla, timeTicks, new Matrix4f());
    }

    public void update(FiguraModelPart root, VanillaModelData vanilla, double timeTicks,
                       Matrix4f modelToWorld) {
        if (bones.isEmpty() && colliders.isEmpty()) {
            return;
        }

        // The Lua driver computes deltaTime = time - lastDelta and returns when
        // it is zero (e.g. when the entity is rendered twice in one frame).
        if (Double.isNaN(lastDelta)) {
            lastDelta = timeTicks;
            return;
        }
        double dt = timeTicks - lastDelta;
        if (!Double.isFinite(dt) || dt < 0) {
            lastDelta = timeTicks;
            lastestDeltaTime = lasterDeltaTime = lastDeltaTime = 1.0;
            return;
        }
        if (dt == 0) {
            return;
        }

        Matrix4f rootTransform = new Matrix4f(modelToWorld).scale(1f / 16f);

        // PhysboneAPI builds colliderGroups in RENDER, before part matrices are
        // refreshed, so colliders use the previous frame's part-to-world data.
        for (int i = 0; i < colliders.size(); i++) {
            PhysBoneCollider collider = colliders.get(i);
            updateColliderBox(collider, collider.part.worldMatrix);
        }

        float lastest = (float) lastestDeltaTime;
        float laster = (float) lasterDeltaTime;

        // Figura renders parts parent-first: a physBone's midRender overwrites
        // its children's matrices *before* those children are rendered. So a
        // child physBone sees the parent's transform from the same frame.
        updateTree(root, rootTransform, vanilla, lastest, laster);

        // POST_RENDER shift in PhysboneAPI.
        lastestDeltaTime = lasterDeltaTime;
        lasterDeltaTime = lastDeltaTime;
        lastDeltaTime = dt;
        lastDelta = timeTicks;
    }

    /**
     * Recursively computes part-to-world matrices and runs each bone, in the
     * same parent-before-child order as Figura's render traversal.
     */
    private void updateTree(FiguraModelPart part, Matrix4f parentWorld,
                            VanillaModelData vanilla, float lastest, float laster) {
        part.applyVanillaTransforms(vanilla);
        part.customization.recalculate();
        Matrix4f world = new Matrix4f(parentWorld).mul(part.customization.positionMatrix);
        part.worldMatrix.set(world);

        PhysBone bone = boneByPart.get(part);
        if (bone != null) {
            Vector3f pivot = new Vector3f(part.customization.pivot)
                    .add(part.customization.offsetPivot);
            bone.worldMatrix.set(world);
            bone.worldBase.set(world.transformPosition(pivot));
            simulate(bone, lastest, laster);
        }

        part.resetVanillaTransforms();

        for (FiguraModelPart child : part.children) {
            updateTree(child, world, vanilla, lastest, laster);
        }
    }

    /**
     * Rebuilds each collider face exactly like PhysboneAPI: a corner position,
     * three permuted world axes and the face-specific size vector.
     */
    private static void updateColliderBox(PhysBoneCollider collider, Matrix4f world) {
        Vector3f to = collider.part.cubeTo;
        float sx = collider.size.x;
        float sy = collider.size.y;
        float sz = collider.size.z;

        // Part axes (colNormalX/Y/Z in the Lua).
        Vector3f ax = world.transformDirection(new Vector3f(1, 0, 0)).normalize();
        Vector3f ay = world.transformDirection(new Vector3f(0, 1, 0)).normalize();
        Vector3f az = world.transformDirection(new Vector3f(0, 0, 1)).normalize();
        Vector3f negAx = new Vector3f(ax).negate();
        Vector3f negAy = new Vector3f(ay).negate();
        Vector3f negAz = new Vector3f(az).negate();

        // s
        setFace(collider, PhysBoneCollider.FACE_S, world,
                to.x, to.y, to.z,
                ax, ay, az, sx, sy, sz);
        // n
        setFace(collider, PhysBoneCollider.FACE_N, world,
                to.x - sx, to.y - sy, to.z - sz,
                negAx, negAy, negAz, sx, sy, sz);
        // e
        setFace(collider, PhysBoneCollider.FACE_E, world,
                to.x, to.y - sy, to.z,
                az, negAy, ax, sz, sy, sx);
        // w
        setFace(collider, PhysBoneCollider.FACE_W, world,
                to.x - sx, to.y, to.z - sz,
                negAz, ay, negAx, sz, sy, sx);
        // u
        setFace(collider, PhysBoneCollider.FACE_U, world,
                to.x, to.y, to.z - sz,
                ax, negAz, ay, sx, sz, sy);
        // d
        setFace(collider, PhysBoneCollider.FACE_D, world,
                to.x - sx, to.y - sy, to.z,
                negAx, az, negAy, sx, sz, sy);
    }

    private static void setFace(PhysBoneCollider collider, int face, Matrix4f world,
                                float x, float y, float z,
                                Vector3f n1, Vector3f n2, Vector3f n3,
                                float sx, float sy, float sz) {
        collider.facePos[face].set(x, y, z);
        world.transformPosition(collider.facePos[face]);
        collider.faceNormals[face][0].set(n1);
        collider.faceNormals[face][1].set(n2);
        collider.faceNormals[face][2].set(n3);
        collider.faceSize[face].set(sx, sy, sz);
    }

    private void simulate(PhysBone bone, float lastestDelta, float lasterDelta) {
        Matrix4f worldMat = bone.worldMatrix;
        Vector3f base = bone.worldBase;
        if (!bone.initialized) {
            bone.pos.set(base);
            bone.velocity.set(0, 0, 0);
            bone.initialized = true;
        }
        if (!Float.isFinite(base.x) || !Float.isFinite(base.y) || !Float.isFinite(base.z)) {
            return;
        }

        float mass = Math.max(bone.mass, 1.0e-4f);
        float speedFactor = (bone.simSpeed * mass) / 100f;
        if (speedFactor <= 0f) {
            return;
        }

        // PhysboneAPI deliberately divides the stored displacement by the
        // *older* lastestDeltaTime, then integrates with lasterDeltaTime.
        Vector3f velocity = new Vector3f(bone.velocity).mul(1f / lastestDelta / speedFactor);

        // Air resistance
        if (bone.airResistance != 0f) {
            Vector3f air = new Vector3f(velocity).mul(-bone.airResistance);
            velocity.add(air.mul(lasterDelta / mass));
        }

        // Spring force
        if (bone.springForce != 0f) {
            Matrix4f equilibRotation = new Matrix4f()
                    .rotateY((float) Math.toRadians(-90))
                    .mul(vecToRotMat(new Vector3f(-bone.equilibrium.x,
                            -bone.equilibrium.y, -bone.equilibrium.z)));
            Matrix4f relativeDirMat = new Matrix4f(worldMat).mul(equilibRotation);
            Vector3f relativeDir = relativeDirMat.transformDirection(new Vector3f(0, 0, -1)).normalize();
            velocity.add(relativeDir.mul(bone.springForce * lasterDelta / (mass * mass)));
        }

        // Custom force
        if (bone.force.lengthSquared() != 0f) {
            velocity.add(new Vector3f(bone.force).mul(lasterDelta / (mass * mass)));
        }

        // Gravity
        velocity.y += bone.gravity * lasterDelta / mass;

        // Direction toward the desired pendulum position
        Vector3f direction = new Vector3f(bone.pos)
                .add(new Vector3f(velocity).mul(lasterDelta * speedFactor))
                .sub(base);
        if (direction.lengthSquared() < 1.0e-8f) {
            direction.set(0, -1, 0);
        } else {
            direction.normalize();
        }

        boolean collided = false;
        float collisionDistance = 0f;
        Vector3f planeNormal = null;
        float colNodePos = 0f;
        Vector3f nodeDir = direction;

        if (!colliders.isEmpty() && bone.nodeDensity >= 1f) {
            // Lua numeric for: node = 1, 2, ... while node <= nodeDensity.
            for (int node = 1; node <= (int) bone.nodeDensity; node++) {
                float nodeLength = (bone.nodeEnd * ((bone.nodeEnd - bone.nodeStart) / bone.nodeEnd)
                        * (node / bone.nodeDensity) + bone.nodeStart) / WORLD_SCALE;
                float len = nodeLength / 16f;
                Vector3f nodePos = new Vector3f(base).add(new Vector3f(nodeDir).mul(len));
                for (PhysBoneCollider collider : colliders) {
                    if (bone.colliderBlacklist.contains(collider.id)) {
                        continue;
                    }
                    float radius = bone.nodeRadius / (16f * WORLD_SCALE);
                    for (int face = 0; face < 6; face++) {
                        if (!collider.faces[face]) {
                            continue;
                        }
                        Vector3f pos = collider.facePos[face];
                        Vector3f nX = collider.faceNormals[face][0];
                        Vector3f nY = collider.faceNormals[face][1];
                        Vector3f nZ = collider.faceNormals[face][2];
                        Vector3f faceSize = collider.faceSize[face];
                        float sizeX = faceSize.x / (16f * WORLD_SCALE);
                        float sizeY = faceSize.y / (16f * WORLD_SCALE);
                        float sizeZ = faceSize.z / (16f * WORLD_SCALE);

                        float diffX = nodePos.x - pos.x;
                        float diffY = nodePos.y - pos.y;
                        float diffZ = nodePos.z - pos.z;
                        float distanceX = diffX * nX.x + diffY * nX.y + diffZ * nX.z;
                        float distanceY = diffX * nY.x + diffY * nY.y + diffZ * nY.z;
                        float distanceZ = diffX * nZ.x + diffY * nZ.y + diffZ * nZ.z;

                        if (sizeZ == 0f) {
                            continue;
                        }
                        float penetration = distanceZ / sizeZ;
                        boolean isXCollided = (distanceZ - radius) <= 0f && -sizeZ <= distanceZ;
                        boolean isYCollided = distanceY <= penetration * sizeY
                                && (penetration * -sizeY) - sizeY <= distanceY
                                && penetration >= -0.5f;
                        boolean isZCollided = distanceX <= penetration * sizeX
                                && (penetration * -sizeX) - sizeX <= distanceX
                                && penetration >= -0.5f;
                        if (isXCollided && isYCollided && isZCollided) {
                            planeNormal = nZ;
                            collisionDistance = distanceZ - radius;
                            collided = true;
                            nodeDir = new Vector3f(nodePos).sub(base).normalize();
                            colNodePos = nodeLength;
                        }
                    }
                }
            }
        }

        if (!collided) {
            Vector3f nextPos = new Vector3f(base).add(new Vector3f(direction).mul(bone.length / 16f / WORLD_SCALE));
            bone.velocity.set(nextPos).sub(bone.pos);
            bone.pos.set(nextPos);
        } else {
            float bounce = bone.bounce * 2.61f;
            Vector3f nextPos = new Vector3f(base).add(new Vector3f(direction)
                    .mul(colNodePos / 16f / WORLD_SCALE))
                    .sub(new Vector3f(planeNormal).mul(collisionDistance));
            nextPos = new Vector3f(base).add(new Vector3f(nextPos).sub(base)
                    .normalize().mul(bone.length / 16f / WORLD_SCALE));
            float dot = velocity.dot(planeNormal);
            Vector3f reflected = new Vector3f(velocity).sub(new Vector3f(planeNormal).mul(bounce * dot));
            bone.velocity.set(reflected).mul(lasterDelta * speedFactor);
            bone.pos.set(nextPos);
        }

        // Convert the world-space pendulum direction back into the bone's local
        // space and derive the pitch/yaw used by the render matrix.
        Vector3f relative = new Vector3f(bone.pos).sub(base);
        new Matrix4f(worldMat).invert().transformDirection(relative).normalize();
        relative.set(
                relative.x * bone.vecMod.z,
                relative.y * bone.vecMod.y,
                relative.z * bone.vecMod.x);
        if (relative.lengthSquared() < 1.0e-8f) {
            relative.set(0, -1, 0);
        } else {
            relative.normalize();
        }
        relative = rotateAroundAxis(relative, new Vector3f(-1, 0, 0), 90f);
        float pitch = (float) Math.toDegrees(Math.asin(clamp(-relative.y, -1f, 1f)));
        float yaw = (float) Math.toDegrees(Math.atan2(relative.x, relative.z));

        applyChildren(bone, pitch, yaw);
    }

    private static boolean isVisible(FiguraModelPart part) {
        for (FiguraModelPart p = part; p != null; p = p.parent) {
            if (!p.customization.visible) {
                return false;
            }
        }
        return true;
    }

    private void applyChildren(PhysBone bone, float pitch, float yaw) {
        if (!isVisible(bone.part)) {
            return;
        }
        Vector3f parentPivot = new Vector3f(bone.part.customization.pivot);
        for (FiguraModelPart child : bone.part.children) {
            if (!isVisible(child)) {
                continue;
            }
            String id = child.name == null ? "" : child.name;
            if (id.equals("PB_Debug_Pivot") || id.equals("PB_Debug_SpringForce")) {
                continue;
            }

            Vector3f pivot = new Vector3f(child.customization.pivot);
            Vector3f rot = new Vector3f(child.customization.rotation);

            Matrix4f m = new Matrix4f();
            m = left(m, new Matrix4f().translate(-pivot.x, -pivot.y, -pivot.z));
            m = left(m, rotZYX(rot.x, rot.y, rot.z));
            m = left(m, new Matrix4f().translate(pivot.x, pivot.y, pivot.z));
            m = left(m, new Matrix4f().translate(-parentPivot.x, -parentPivot.y, -parentPivot.z));

            if (!id.equals("PB_Debug_Direction") && !id.equals("PB_Debug_NodeRadius")) {
                m = left(m, rotZYX(0, 0, bone.rotMod.z));
                m = left(m, rotZYX(0, bone.rotMod.y, 0));
                m = left(m, rotZYX(bone.rotMod.x, 0, 0));
                m = left(m, rotZYX(0, bone.rollMod, 0));
            }

            m = left(m, rotZYX(0, -90, 0));
            m = left(m, rotZYX(pitch, 0, yaw));
            m = left(m, new Matrix4f().translate(parentPivot.x, parentPivot.y, parentPivot.z));

            child.customization.setMatrix(m);
        }
    }

    // ------------------------------------------------------------------
    //  helpers
    // ------------------------------------------------------------------

    private static Matrix4f left(Matrix4f current, Matrix4f op) {
        return op.mul(current);
    }

    private static Matrix4f rotZYX(float xDeg, float yDeg, float zDeg) {
        float x = (float) Math.toRadians(xDeg);
        float y = (float) Math.toRadians(yDeg);
        float z = (float) Math.toRadians(zDeg);
        return new Matrix4f().rotateZ(z).rotateY(y).rotateX(x);
    }

    private static Vector3f rotateAroundAxis(Vector3f vec, Vector3f axis, float degrees) {
        Vector3f normalized = new Vector3f(axis).normalize();
        Quaternionf q = new Quaternionf().fromAxisAngleDeg(normalized.x, normalized.y, normalized.z, degrees);
        return q.transform(new Vector3f(vec));
    }

    private static Matrix4f vecToRotMat(Vector3f vec) {
        Vector3f w = new Vector3f(vec).normalize();
        Vector3f u = new Vector3f(1, 0, 0);
        if (Math.abs(u.dot(w)) > 0.7f) {
            u.set(0, 1, 0);
        }
        Vector3f v = new Vector3f(w).cross(u);
        u = new Vector3f(v).cross(w);
        // PhysboneAPI builds mat4(col(u), col(v), col(w), col(0,0,0,1)).
        // JOML's m<column><row> setters make m00/m01/m02 column 0, so this
        // assigns u, v and w as the matrix columns.
        Matrix4f m = new Matrix4f();
        m.m00(u.x).m01(u.y).m02(u.z).m03(0);
        m.m10(v.x).m11(v.y).m12(v.z).m13(0);
        m.m20(w.x).m21(w.y).m22(w.z).m23(0);
        m.m30(0).m31(0).m32(0).m33(1);
        return m;
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
