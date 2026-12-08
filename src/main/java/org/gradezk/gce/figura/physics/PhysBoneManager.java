package org.gradezk.gce.figura.physics;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.gradezk.gce.figura.model.FiguraModelPart;
import org.gradezk.gce.figura.model.ParentType;
import org.gradezk.gce.figura.model.PartCustomization;
import org.gradezk.gce.figura.model.VanillaModelData;
import org.gradezk.gce.figura.model.Vertex;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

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
    private static final Logger LOGGER = LoggerFactory.getLogger("gce-figura-physics");

    private final List<PhysBone> bones = new ArrayList<>();
    private final List<PhysBoneCollider> colliders = new ArrayList<>();
    private final Map<FiguraModelPart, PhysBone> boneByPart = new HashMap<>();
    private final Map<String, PhysBoneConfig> configByPart = new HashMap<>();

    // Optional Rust solver. When null, the Java reference solver below is used.
    private NativePhysicsSolver nativeSolver;
    /** Scratch array shared by every native solve call, see the O_ indices in Rust. */
    private final float[] nativeIo = new float[NativePhysicsSolver.IO_LENGTH];
    private float[] nativeColliderData = new float[0];
    private int[] nativeColliderMasks = new int[0];
    private float[] nativeWorldBoxes = new float[0];
    /** World snapshot last copied into the native state (see {@link #uploadNativeFrame}). */
    private float[] lastUploadedWorldBoxes;
    /** True when the solver should use the shared tick snapshot for this avatar. */
    private boolean worldShared;
    private boolean nativeEnabled = true;
    /** Wall-clock time of the last physics update, in nanoseconds. */
    private long lastStepNanos = 0L;

    // Reused scratch objects. The physics pass runs for every avatar every
    // frame; allocating JOML matrices/vectors here was creating tens of
    // thousands of short-lived objects per frame in crowded scenes.
    private final Matrix4f scratchRootTransform = new Matrix4f();
    private final Matrix4f scratchRootWorld = new Matrix4f();
    private final Matrix4f scratchColliderWorld = new Matrix4f();
    private final Matrix4f scratchChildMatrix = new Matrix4f();
    private final Matrix4f scratchChildOp = new Matrix4f();
    private final Matrix4f scratchChildTmp = new Matrix4f();
    private final Vector3f scratchPivot = new Vector3f();
    private final Vector3f scratchAxisX = new Vector3f();
    private final Vector3f scratchAxisY = new Vector3f();
    private final Vector3f scratchAxisZ = new Vector3f();
    private final Vector3f scratchNegAxisX = new Vector3f();
    private final Vector3f scratchNegAxisY = new Vector3f();
    private final Vector3f scratchNegAxisZ = new Vector3f();
    private final Vector3f scratchChildPivot = new Vector3f();
    private final Vector3f scratchChildRot = new Vector3f();
    private final Vector3f scratchOrientation = new Vector3f();
    private final Matrix4f scratchOrientationMatrix = new Matrix4f();
    private final Quaternionf scratchOrientationQuat = new Quaternionf();

    /** Transform the bone state was last projected with. */
    private final Matrix4f lastTransform = new Matrix4f();
    private boolean hasTransform;

    /** A frame is never integrated by more than this many ticks. */
    private static final double MAX_STEP_TICKS = 2.0;

    /** True when this manager is simulated by the native (Rust) solver. */
    public boolean isNativeActive() {
        return nativeSolver != null;
    }

    /** Duration of the last physics update for this avatar layer, in milliseconds. */
    public double getLastStepMillis() {
        return lastStepNanos / 1_000_000.0;
    }

    /** Releases the native solver state (used by the stress-test cleanup). */
    public void close() {
        if (nativeSolver != null) {
            nativeSolver.close();
            nativeSolver = null;
        }
        nativeEnabled = false;
    }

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
        if (manager.hasBodyCollision()) {
            manager.addPlayerBodyColliders(root);
        }
        manager.computeBlacklistMasks();
        manager.markPhysicsParts();
        if (!manager.bones.isEmpty() && manager.nativeEnabled) {
            manager.nativeSolver = NativePhysicsSolver.create();
        }
        return manager;
    }

    /**
     * Marks every part whose world matrix the physics pass needs: each bone and
     * collider, plus all of their ancestors. Subtrees that contain neither (for
     * example decorative cubes of a large avatar) no longer have their
     * transforms recomputed twice per frame.
     */
    private void markPhysicsParts() {
        for (PhysBone bone : bones) {
            markUpwards(bone.part);
        }
        for (PhysBoneCollider collider : colliders) {
            markUpwards(collider.part);
        }
    }

    private static void markUpwards(FiguraModelPart part) {
        for (FiguraModelPart p = part; p != null && !p.physicsRelevant; p = p.parent) {
            p.physicsRelevant = true;
        }
    }

    /**
     * Resolves each bone's collider blacklist into a bit mask once, instead of
     * walking the collider list and a string set for every bone every frame.
     */
    private void computeBlacklistMasks() {
        for (PhysBone bone : bones) {
            if (bone.colliderBlacklist.isEmpty()) {
                bone.colliderBlacklistMask = 0L;
                continue;
            }
            long mask = 0L;
            for (int i = 0; i < colliders.size() && i < 64; i++) {
                if (bone.colliderBlacklist.contains(colliders.get(i).id)) {
                    mask |= 1L << i;
                }
            }
            bone.colliderBlacklistMask = mask;
        }
    }

    private boolean hasBodyCollision() {
        for (PhysBone bone : bones) {
            if (bone.bodyCollision) {
                return true;
            }
        }
        return false;
    }

    /**
     * Adds invisible collider boxes matching the vanilla player body. This is
     * the same collider geometry the hair/rope physics uses, so tails no longer
     * swing through the legs or torso.
     */
    private void addPlayerBodyColliders(FiguraModelPart root) {
        addBodyCollider(root, "gce_body_collider", ParentType.Body,
                0f, 24f, 0f, -4f, 12f, -2f, 4f, 24f, 2f);
        addBodyCollider(root, "gce_head_collider", ParentType.Head,
                0f, 24f, 0f, -4f, 24f, -4f, 4f, 32f, 4f);
        // Fallback geometry only; updateBodyColliderGeometry replaces it with
        // the real vanilla cubes. Coordinates are already in avatar space, so
        // the model's left limb has negative x (vanilla x is mirrored).
        addBodyCollider(root, "gce_left_leg_collider", ParentType.LeftLeg,
                -1.9f, 12f, 0f, -4f, 0f, -2f, 0f, 12f, 2f);
        addBodyCollider(root, "gce_right_leg_collider", ParentType.RightLeg,
                1.9f, 12f, 0f, 0f, 0f, -2f, 4f, 12f, 2f);
        addBodyCollider(root, "gce_left_arm_collider", ParentType.LeftArm,
                -5f, 22f, 0f, -8f, 12f, -2f, -4f, 24f, 2f);
        addBodyCollider(root, "gce_right_arm_collider", ParentType.RightArm,
                5f, 22f, 0f, 4f, 12f, -2f, 8f, 24f, 2f);
    }

    /**
     * Rebuilds a generated body collider from the actual vanilla part cubes.
     *
     * <p>The vanilla player model is rendered through
     * {@code scale(-1,-1,1) * PlayerRenderer.scale(0.9375) * translate(0,-1.501,0)},
     * while {@code FiguraAvatar.render} cancels that with
     * {@code translate(0,1.5,0) * rotateZ(180) * scale(1/16)}. The net avatar
     * space for a vanilla point {@code v} is therefore
     * {@code (-v.x, 24 - v.y, v.z)}: <b>x is mirrored</b> as well as y. Using
     * {@code +v.x} here puts every left/right part on the opposite side, so the
     * collider for the right leg ends up on the left leg (and swings with the
     * wrong phase).</p>
     */
    private static void updateBodyColliderGeometry(PhysBoneCollider collider,
                                                   VanillaModelData vanilla) {
        VanillaModelData.PartData data = vanilla.partMap.get(collider.part.parentType);
        if (data == null || !data.hasBounds) {
            return;
        }
        float pivotX = -data.pos.x;
        float pivotY = 24f - data.pos.y;
        float pivotZ = -data.pos.z;

        // Negating x flips the interval as well.
        float fromX = pivotX - data.maxX;
        float toX = pivotX - data.minX;
        float fromY = pivotY - data.maxY;
        float toY = pivotY - data.minY;
        float fromZ = pivotZ + data.minZ;
        float toZ = pivotZ + data.maxZ;

        collider.part.customization.setPivot(pivotX, pivotY, pivotZ);
        collider.part.cubeFrom.set(fromX, fromY, fromZ);
        collider.part.cubeTo.set(toX, toY, toZ);
        collider.size.set(toX - fromX, toY - fromY, toZ - fromZ);
        collider.offset.set(toX - pivotX, toY - pivotY, toZ - pivotZ);
    }

    private void addBodyCollider(FiguraModelPart root, String name, ParentType parentType,
                                 float pivotX, float pivotY, float pivotZ,
                                 float fromX, float fromY, float fromZ,
                                 float toX, float toY, float toZ) {
        PartCustomization customization = new PartCustomization();
        customization.needsMatrixRecalculation = true;
        customization.setPivot(pivotX, pivotY, pivotZ);
        customization.visible = false;
        customization.alpha = 0f;

        FiguraModelPart part = new FiguraModelPart(name, customization);
        part.parentType = parentType;
        part.isCube = true;
        part.cubeFrom.set(fromX, fromY, fromZ);
        part.cubeTo.set(toX, toY, toZ);
        root.addChild(part);
        createCollider(part);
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
            PhysBone bone = createBone(part, preset, config != null && config.chain);
            if (config != null) {
                applyConfig(bone, config);
            }
        }

        for (FiguraModelPart child : part.children) {
            scanPart(child);
        }
    }

    private static PhysBonePreset presetByName(String name) {
        return PhysBonePreset.byNameOrDefault(name);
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
                case "bodycollision" -> bone.bodyCollision = v[0] != 0f;
                case "worldcollision" -> bone.worldCollision = v[0] != 0f;
                case "collisionradius" -> bone.collisionRadius = v[0];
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
        // Keep the original PhysboneAPI naming rules so existing rope and
        // breast models are not reinterpreted. New presets are selected via
        // the sidecar "preset" field instead.
        if (name.startsWith("PhysBoob") || name.startsWith("physBoob")) {
            return PhysBonePreset.boob();
        }
        if (name.startsWith("PhysBone") || name.startsWith("physBone")) {
            return PhysBonePreset.standard();
        }
        return null;
    }

    private PhysBone createBone(FiguraModelPart part, PhysBonePreset preset,
                                boolean chainInference) {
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
        // BoneEnd child. When a chain has no explicit BoneEnd (the common case
        // for exported tails/hair) the next child group is used, and a leaf
        // bone falls back to its own visible cube extent.
        Vector3f endOffset = null;
        float roll = 0f;
        if (boneEnd != null) {
            endOffset = new Vector3f(boneEnd.customization.pivot).sub(pivot);
            roll = boneEnd.customization.rotation.y;
        } else if (chainInference) {
            // Opt-in only. Existing rope/breast models without a BoneEnd must
            // keep their original length/rotMod, or their physics changes.
            ChainEnd chainEnd = findChainEnd(part, pivot);
            if (chainEnd != null) {
                endOffset = chainEnd.offset();
                roll = chainEnd.roll();
            }
        }
        if (endOffset != null && endOffset.lengthSquared() > 1.0e-6f) {
            Vector3f dir = new Vector3f(endOffset).normalize();
            Vector3f rotModVec = rotateAroundAxis(dir, new Vector3f(-1, 0, 0), 90f);
            float pitch = (float) Math.toDegrees(Math.asin(clamp(-rotModVec.y, -1f, 1f)));
            float yaw = (float) Math.toDegrees(Math.atan2(rotModVec.x, rotModVec.z));
            bone.rotMod.set(-pitch, 0, -yaw);
            bone.rollMod = roll;
            bone.length = endOffset.length();
            bone.nodeEnd = bone.length;
            if (chainInference && spring == null && bone.springForce != 0f) {
                // Only inferred chains pull toward their own rest direction.
                // Boob/rope presets must keep their authored equilibrium.
                bone.equilibrium.set(dir);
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

    /**
     * Rest direction of a bone when no explicit {@code BoneEnd} child exists.
     * The next group in the chain wins; leaf bones use the centre of their
     * farthest cube so the last segment still has a length.
     */
    private static ChainEnd findChainEnd(FiguraModelPart part, Vector3f pivot) {
        for (FiguraModelPart child : part.children) {
            String name = child.name == null ? "" : child.name.toLowerCase(Locale.ROOT);
            if (child.isCube || name.startsWith("springforce") || name.startsWith("boneend")
                    || name.startsWith("pb_debug")) {
                continue;
            }
            Vector3f offset = new Vector3f(child.customization.pivot).sub(pivot);
            if (offset.lengthSquared() > 1.0e-6f) {
                return new ChainEnd(offset, 0f);
            }
        }

        Vector3f best = null;
        float bestLength = 0f;
        for (FiguraModelPart child : part.children) {
            if (!child.isCube) {
                continue;
            }
            Vector3f centre = new Vector3f(child.cubeFrom).add(child.cubeTo).mul(0.5f).sub(pivot);
            float length = centre.length();
            if (length > bestLength) {
                bestLength = length;
                best = centre;
            }
        }
        return best == null ? null : new ChainEnd(best, 0f);
    }

    private record ChainEnd(Vector3f offset, float roll) {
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
        update(root, vanilla, timeTicks, new Matrix4f().scale(1f / 16f));
    }

    public void update(FiguraModelPart root, VanillaModelData vanilla, double timeTicks,
                       Matrix4f avatarToWorld) {
        update(root, vanilla, timeTicks, avatarToWorld, true);
    }

    /**
     * @param avatarToWorld transform from avatar-model units to world space,
     *                      exactly as the avatar is rendered (already includes
     *                      the 1/16 model scale and every render compensation).
     * @param physicsTime   monotonic physics clock in ticks. Unlike the entity
     *                      tick count it keeps advancing while a menu pauses the
     *                      game, so bones settle in inventory/editor previews.
     * @param advance       false when this avatar was already advanced earlier
     *                      in the same render frame. Physics then only
     *                      re-projects the current bone state onto
     *                      {@code avatarToWorld}; it does not integrate again.
     */
    public void update(FiguraModelPart root, VanillaModelData vanilla, double physicsTime,
                       Matrix4f avatarToWorld, boolean advance) {
        if (bones.isEmpty() && colliders.isEmpty()) {
            lastStepNanos = 0L;
            return;
        }
        if (avatarToWorld == null) {
            avatarToWorld = scratchRootTransform.identity().scale(1f / 16f);
        }
        // A second render of the same avatar in this frame (inventory/editor
        // preview) must not step the simulation again.
        if (!advance) {
            syncPose(root, vanilla, avatarToWorld);
            return;
        }

        lastStepNanos = 0L;
        long stepStart = System.nanoTime();

        // The Lua driver computes deltaTime = time - lastDelta and returns when
        // it is zero (e.g. when the entity is rendered twice in one frame).
        if (Double.isNaN(lastDelta)) {
            lastDelta = physicsTime;
            syncPose(root, vanilla, avatarToWorld);
            return;
        }
        double dt = physicsTime - lastDelta;
        if (!Double.isFinite(dt) || dt < 0) {
            lastDelta = physicsTime;
            lastestDeltaTime = lasterDeltaTime = lastDeltaTime = 1.0;
            syncPose(root, vanilla, avatarToWorld);
            return;
        }
        if (dt > MAX_STEP_TICKS) {
            dt = MAX_STEP_TICKS;
        }
        if (dt == 0) {
            syncPose(root, vanilla, avatarToWorld);
            return;
        }

        Matrix4f rootTransform = scratchRootTransform.set(avatarToWorld);

        // PhysboneAPI builds colliderGroups in RENDER, before part matrices are
        // refreshed, so model-authored colliders use the previous frame's
        // part-to-world data. Generated body colliders are different: they must
        // follow the limbs the player sees *this* frame, otherwise the boxes
        // lag a frame while walking and the arm/leg swing looks offset.
        Matrix4f rootWorld = null;
        for (int i = 0; i < colliders.size(); i++) {
            PhysBoneCollider collider = colliders.get(i);
            if (collider.id.startsWith("gce_") && vanilla != null) {
                if (rootWorld == null) {
                    rootWorld = computeRootWorld(root, rootTransform, vanilla);
                }
                updateBodyColliderGeometry(collider, vanilla);
                updateBodyColliderBox(collider, vanilla, rootWorld);
            } else {
                updateColliderBox(collider, collider.part.worldMatrix);
            }
        }

        if (nativeSolver != null) {
            try {
                uploadNativeFrame();
            } catch (Throwable t) {
                LOGGER.warn("Native physics upload failed; falling back to the Java solver", t);
                nativeSolver.close();
                nativeSolver = null;
                nativeEnabled = false;
            }
        }

        float lastest = (float) lastestDeltaTime;
        float laster = (float) lasterDeltaTime;

        // Figura renders parts parent-first: a physBone's midRender overwrites
        // its children's matrices *before* those children are rendered. So a
        // child physBone sees the parent's transform from the same frame.
        updateTree(root, rootTransform, vanilla, lastest, laster, true);
        lastTransform.set(avatarToWorld);
        hasTransform = true;

        // POST_RENDER shift in PhysboneAPI.
        lastestDeltaTime = lasterDeltaTime;
        lasterDeltaTime = lastDeltaTime;
        lastDeltaTime = dt;
        lastDelta = physicsTime;
        lastStepNanos = System.nanoTime() - stepStart;
    }

    /**
     * Re-projects the current bone state onto {@code avatarToWorld} without
     * integrating. Called for extra draws of the same avatar in one frame
     * (inventory/editor previews) and while the game is paused, when the same
     * simulation is shown through a different pose.
     */
    public void syncPose(FiguraModelPart root, VanillaModelData vanilla, Matrix4f avatarToWorld) {
        if (bones.isEmpty() && colliders.isEmpty()) {
            return;
        }
        if (avatarToWorld == null) {
            return;
        }
        if (hasTransform && lastTransform.equals(avatarToWorld, 1.0e-5f)) {
            return;
        }
        updateTree(root, avatarToWorld, vanilla, 0f, 0f, false);
        lastTransform.set(avatarToWorld);
        hasTransform = true;
    }

    /**
     * Recursively computes part-to-world matrices and runs each bone, in the
     * same parent-before-child order as Figura's render traversal.
     */
    private void updateTree(FiguraModelPart part, Matrix4f parentWorld,
                            VanillaModelData vanilla, float lastest, float laster,
                            boolean simulate) {
        if (!part.physicsRelevant) {
            return;
        }
        part.applyVanillaTransforms(vanilla);
        part.customization.recalculate();
        part.worldMatrix.set(parentWorld).mul(part.customization.positionMatrix);

        PhysBone bone = boneByPart.get(part);
        if (bone != null) {
            Vector3f pivot = scratchPivot.set(part.customization.pivot)
                    .add(part.customization.offsetPivot);
            bone.worldMatrix.set(part.worldMatrix);
            part.worldMatrix.transformPosition(pivot.x, pivot.y, pivot.z, bone.worldBase);
            if (simulate) {
                simulate(bone, lastest, laster);
            } else {
                applyOrientation(bone);
            }
        }

        part.resetVanillaTransforms();

        for (FiguraModelPart child : part.children) {
            updateTree(child, part.worldMatrix, vanilla, lastest, laster, simulate);
        }
    }

    /**
     * Computes the root part's world matrix without disturbing the offsets that
     * {@link #updateTree} will apply later in the same frame.
     */
    private Matrix4f computeRootWorld(FiguraModelPart root, Matrix4f rootTransform,
                                      VanillaModelData vanilla) {
        root.applyVanillaTransforms(vanilla);
        root.customization.recalculate();
        scratchRootWorld.set(rootTransform).mul(root.customization.positionMatrix);
        root.resetVanillaTransforms();
        return scratchRootWorld;
    }

    /**
     * Builds a generated body collider from the current vanilla pose instead of
     * the previous frame's matrix, so the limb boxes match the rendered limbs.
     */
    private void updateBodyColliderBox(PhysBoneCollider collider, VanillaModelData vanilla,
                                       Matrix4f rootWorld) {
        FiguraModelPart part = collider.part;
        part.applyVanillaTransforms(vanilla);
        part.customization.recalculate();
        scratchColliderWorld.set(rootWorld).mul(part.customization.positionMatrix);
        updateColliderBox(collider, scratchColliderWorld);
        part.resetVanillaTransforms();
    }

    /**
     * Rebuilds each collider face exactly like PhysboneAPI: a corner position,
     * three permuted world axes and the face-specific size vector.
     */
    private void updateColliderBox(PhysBoneCollider collider, Matrix4f world) {
        Vector3f to = collider.part.cubeTo;
        float sx = collider.size.x;
        float sy = collider.size.y;
        float sz = collider.size.z;

        // Part axes (colNormalX/Y/Z in the Lua).
        Vector3f ax = scratchAxisX;
        Vector3f ay = scratchAxisY;
        Vector3f az = scratchAxisZ;
        world.transformDirection(1f, 0f, 0f, ax).normalize();
        world.transformDirection(0f, 1f, 0f, ay).normalize();
        world.transformDirection(0f, 0f, 1f, az).normalize();
        Vector3f negAx = scratchNegAxisX.set(-ax.x, -ax.y, -ax.z);
        Vector3f negAy = scratchNegAxisY.set(-ay.x, -ay.y, -ay.z);
        Vector3f negAz = scratchNegAxisZ.set(-az.x, -az.y, -az.z);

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

    /**
     * Uploads this frame's collider faces and world block boxes to the native
     * solver. Colliders are rebuilt every frame because body colliders follow
     * the vanilla limb animation.
     */
    private void uploadNativeFrame() {
        int count = colliders.size();
        int needed = count * 6 * 15;
        if (nativeColliderData.length != needed) {
            nativeColliderData = new float[needed];
        }
        if (nativeColliderMasks.length != count) {
            nativeColliderMasks = new int[count];
        }
        int o = 0;
        for (int ci = 0; ci < count; ci++) {
            PhysBoneCollider collider = colliders.get(ci);
            int mask = 0;
            for (int face = 0; face < 6; face++) {
                if (collider.faces[face]) {
                    mask |= 1 << face;
                }
                Vector3f pos = collider.facePos[face];
                nativeColliderData[o++] = pos.x;
                nativeColliderData[o++] = pos.y;
                nativeColliderData[o++] = pos.z;
                Vector3f[] normals = collider.faceNormals[face];
                for (Vector3f normal : normals) {
                    nativeColliderData[o++] = normal.x;
                    nativeColliderData[o++] = normal.y;
                    nativeColliderData[o++] = normal.z;
                }
                Vector3f size = collider.faceSize[face];
                nativeColliderData[o++] = size.x;
                nativeColliderData[o++] = size.y;
                nativeColliderData[o++] = size.z;
            }
            nativeColliderMasks[ci] = mask;
        }

        collectWorldBoxes();
        boolean uploadWorld = !worldShared && nativeWorldBoxes != lastUploadedWorldBoxes;
        nativeSolver.setFrame(nativeColliderData, nativeColliderMasks,
                uploadWorld ? nativeWorldBoxes : lastUploadedWorldBoxes, uploadWorld);
        if (uploadWorld) {
            lastUploadedWorldBoxes = nativeWorldBoxes;
        }
    }

    /**
     * Snapshots world block collision boxes near the simulated bones. The
     * native solver re-samples each bone against this list, so the expensive
     * {@code getCollisionShape} calls happen once per frame instead of once per
     * sample point. The snapshot is inflated by the longest bone plus a block
     * of margin to cover the whole pendulum swing.
     *
     * <p>The result is shared between all avatars in the same block region for
     * the current game tick. In a crowd (and in the stress test) every avatar
     * would otherwise scan and re-sample the same blocks.</p>
     */
    private void collectWorldBoxes() {
        boolean any = false;
        float maxLength = 0f;
        float maxRadius = 0f;
        for (PhysBone bone : bones) {
            if (bone.worldCollision) {
                any = true;
                maxLength = Math.max(maxLength, bone.length / 16f / WORLD_SCALE);
                maxRadius = Math.max(maxRadius, bone.collisionRadius);
            }
        }
        if (!any) {
            nativeWorldBoxes = WorldCollisionCache.EMPTY;
            worldShared = false;
            return;
        }
        Level level = Minecraft.getInstance().level;
        if (level == null) {
            nativeWorldBoxes = WorldCollisionCache.EMPTY;
            worldShared = false;
            return;
        }

        float minX = Float.POSITIVE_INFINITY;
        float minY = Float.POSITIVE_INFINITY;
        float minZ = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY;
        float maxY = Float.NEGATIVE_INFINITY;
        float maxZ = Float.NEGATIVE_INFINITY;
        boolean havePoint = false;
        for (PhysBone bone : bones) {
            if (!bone.worldCollision || !bone.initialized) {
                continue;
            }
            if (isFinite(bone.worldBase)) {
                minX = Math.min(minX, bone.worldBase.x);
                minY = Math.min(minY, bone.worldBase.y);
                minZ = Math.min(minZ, bone.worldBase.z);
                maxX = Math.max(maxX, bone.worldBase.x);
                maxY = Math.max(maxY, bone.worldBase.y);
                maxZ = Math.max(maxZ, bone.worldBase.z);
                havePoint = true;
            }
            if (isFinite(bone.pos)) {
                minX = Math.min(minX, bone.pos.x);
                minY = Math.min(minY, bone.pos.y);
                minZ = Math.min(minZ, bone.pos.z);
                maxX = Math.max(maxX, bone.pos.x);
                maxY = Math.max(maxY, bone.pos.y);
                maxZ = Math.max(maxZ, bone.pos.z);
                havePoint = true;
            }
        }
        if (!havePoint) {
            nativeWorldBoxes = WorldCollisionCache.EMPTY;
            return;
        }

        float margin = maxLength + maxRadius + 1f;
        int blockMinX = floor(minX - margin);
        int blockMinY = floor(minY - margin);
        int blockMinZ = floor(minZ - margin);
        int blockMaxX = floor(maxX + margin);
        int blockMaxY = floor(maxY + margin);
        int blockMaxZ = floor(maxZ + margin);
        long volume = (long) (blockMaxX - blockMinX + 1)
                * (blockMaxY - blockMinY + 1)
                * (blockMaxZ - blockMinZ + 1);
        if (volume <= 0 || volume > WorldCollisionCache.MAX_VOLUME) {
            nativeWorldBoxes = WorldCollisionCache.EMPTY;
            worldShared = false;
            return;
        }

        float[] local = WorldCollisionCache.get(level,
                blockMinX, blockMinY, blockMinZ, blockMaxX, blockMaxY, blockMaxZ);
        if (local == null) {
            // Covered by the tick's shared snapshot; nothing to copy.
            nativeWorldBoxes = WorldCollisionCache.EMPTY;
            worldShared = true;
        } else {
            nativeWorldBoxes = local;
            worldShared = false;
        }
    }

    private static int floor(float value) {
        return (int) Math.floor(value);
    }

    private static boolean isFinite(Vector3f v) {
        return Float.isFinite(v.x) && Float.isFinite(v.y) && Float.isFinite(v.z);
    }

    private void simulate(PhysBone bone, float lastestDelta, float lasterDelta) {
        if (nativeSolver != null) {
            try {
                simulateNative(bone, lastestDelta, lasterDelta);
                return;
            } catch (Throwable t) {
                // A broken native library must never take the game down.
                LOGGER.warn("Native physics failed; falling back to the Java solver", t);
                nativeSolver.close();
                nativeSolver = null;
                nativeEnabled = false;
            }
        }
        simulateJava(bone, lastestDelta, lasterDelta);
    }

    private void simulateNative(PhysBone bone, float lastestDelta, float lasterDelta) {
        float[] b = nativeIo;
        Vector3f base = bone.worldBase;
        b[0] = base.x;
        b[1] = base.y;
        b[2] = base.z;
        b[3] = bone.pos.x;
        b[4] = bone.pos.y;
        b[5] = bone.pos.z;
        b[6] = bone.velocity.x;
        b[7] = bone.velocity.y;
        b[8] = bone.velocity.z;
        b[9] = bone.initialized ? 1f : 0f;
        b[10] = bone.mass;
        b[11] = bone.length;
        b[12] = bone.gravity;
        b[13] = bone.airResistance;
        b[14] = bone.simSpeed;
        b[15] = bone.equilibrium.x;
        b[16] = bone.equilibrium.y;
        b[17] = bone.equilibrium.z;
        b[18] = bone.springForce;
        b[19] = bone.force.x;
        b[20] = bone.force.y;
        b[21] = bone.force.z;
        b[22] = bone.rotMod.x;
        b[23] = bone.rotMod.y;
        b[24] = bone.rotMod.z;
        b[25] = bone.vecMod.x;
        b[26] = bone.vecMod.y;
        b[27] = bone.vecMod.z;
        b[28] = bone.rollMod;
        b[29] = bone.nodeStart;
        b[30] = bone.nodeEnd;
        b[31] = bone.nodeDensity;
        b[32] = bone.nodeRadius;
        b[33] = bone.bounce;
        b[34] = bone.worldCollision ? 1f : 0f;
        b[35] = bone.collisionRadius;
        b[36] = lastestDelta;
        b[37] = lasterDelta;
        packMatrix(bone.worldMatrix, b, 38);

        long blacklist = bone.colliderBlacklistMask;

        nativeSolver.solve(b, blacklist);

        bone.pos.set(b[3], b[4], b[5]);
        bone.velocity.set(b[6], b[7], b[8]);
        bone.initialized = b[9] != 0f;
        bone.collided = b[54] != 0f;
        if (b[57] != 0f) {
            applyChildren(bone, b[55], b[56]);
        }
    }

    /** Packs a JOML matrix as 16 column-major floats (m00, m01, ... m33). */
    private static void packMatrix(Matrix4f m, float[] out, int offset) {
        out[offset] = m.m00();
        out[offset + 1] = m.m01();
        out[offset + 2] = m.m02();
        out[offset + 3] = m.m03();
        out[offset + 4] = m.m10();
        out[offset + 5] = m.m11();
        out[offset + 6] = m.m12();
        out[offset + 7] = m.m13();
        out[offset + 8] = m.m20();
        out[offset + 9] = m.m21();
        out[offset + 10] = m.m22();
        out[offset + 11] = m.m23();
        out[offset + 12] = m.m30();
        out[offset + 13] = m.m31();
        out[offset + 14] = m.m32();
        out[offset + 15] = m.m33();
    }

    private void simulateJava(PhysBone bone, float lastestDelta, float lasterDelta) {
        Matrix4f worldMat = bone.worldMatrix;
        Vector3f base = bone.worldBase;
        bone.collided = false;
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
            Vector3f relativeDir = equilibriumWorldDir(bone, worldMat);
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
            Vector3f nodePos = scratchPivot;
            for (int node = 1; node <= (int) bone.nodeDensity; node++) {
                float nodeLength = (bone.nodeEnd * ((bone.nodeEnd - bone.nodeStart) / bone.nodeEnd)
                        * (node / bone.nodeDensity) + bone.nodeStart) / WORLD_SCALE;
                float len = nodeLength / 16f;
                nodePos.set(base).add(nodeDir.x * len, nodeDir.y * len, nodeDir.z * len);
                for (int ci = 0; ci < colliders.size(); ci++) {
                    if (ci < 64 && (bone.colliderBlacklistMask & (1L << ci)) != 0L) {
                        continue;
                    }
                    PhysBoneCollider collider = colliders.get(ci);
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
                            bone.collided = true;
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

        // World collision: push the tip out of a block along the block normal
        // and keep the bone length, so the tail slides around walls instead of
        // shortening or snapping to the pivot.
        if (bone.worldCollision) {
            Vector3f corrected = resolveWorldCollision(base, bone.pos, bone.collisionRadius);
            if (corrected.distanceSquared(bone.pos) > 1.0e-8f) {
                bone.velocity.mul(0.35f);
                bone.pos.set(corrected);
                bone.collided = true;
            }
        }

        applyOrientation(bone);
    }

    /**
     * Converts the bone's current world-space tip back into its render matrix
     * and re-applies the child transforms. Used by the solver after a step and
     * by {@link #syncPose} for extra draws that must not integrate again.
     */
    private void applyOrientation(PhysBone bone) {
        if (!bone.initialized) {
            return;
        }
        // World direction from pivot to tip -> bone-local direction.
        Vector3f relative = scratchOrientation.set(bone.pos).sub(bone.worldBase);
        if (relative.lengthSquared() >= 1.0e-8f) {
            scratchOrientationMatrix.set(bone.worldMatrix).invert();
            scratchOrientationMatrix.transformDirection(relative);
        }
        if (relative.lengthSquared() < 1.0e-8f) {
            relative.set(0, -1, 0);
        } else {
            relative.normalize();
            relative.set(
                    relative.x * bone.vecMod.z,
                    relative.y * bone.vecMod.y,
                    relative.z * bone.vecMod.x);
            if (relative.lengthSquared() < 1.0e-8f) {
                relative.set(0, -1, 0);
            } else {
                relative.normalize();
            }
        }
        scratchOrientationQuat.fromAxisAngleDeg(-1f, 0f, 0f, 90f);
        scratchOrientationQuat.transform(relative);
        float pitch = (float) Math.toDegrees(Math.asin(clamp(-relative.y, -1f, 1f)));
        float yaw = (float) Math.toDegrees(Math.atan2(relative.x, relative.z));
        applyChildren(bone, pitch, yaw);
    }

    /**
     * If the tip is inside a block, pushes it out along the nearest block face
     * and keeps the bone length. This avoids the "tip teleports inward" look
     * of a shortening collision response.
     */
    private static Vector3f resolveWorldCollision(Vector3f base, Vector3f end, float radius) {
        Level level = Minecraft.getInstance().level;
        if (level == null || radius <= 0f) {
            return end;
        }
        Vector3f delta = new Vector3f(end).sub(base);
        float distance = delta.length();
        if (distance < 1.0e-5f) {
            return end;
        }
        Vector3f direction = new Vector3f(delta).div(distance);
        int steps = Math.max(6, (int) Math.ceil(distance / 0.03f));
        for (int i = 1; i <= steps; i++) {
            Vector3f point = new Vector3f(base)
                    .add(new Vector3f(direction).mul(distance * i / steps));
            Vector3f push = worldPush(level, point, radius);
            if (push == null) {
                continue;
            }
            Vector3f corrected = new Vector3f(point).add(push);
            Vector3f correctedDir = corrected.sub(base);
            if (correctedDir.lengthSquared() < 1.0e-8f) {
                return end;
            }
            correctedDir.normalize().mul(distance);
            return new Vector3f(base).add(correctedDir);
        }
        return end;
    }

    private static Vector3f worldPush(Level level, Vector3f point, float radius) {
        AABB probe = new AABB(
                point.x - radius, point.y - radius, point.z - radius,
                point.x + radius, point.y + radius, point.z + radius);
        BlockPos min = BlockPos.containing(probe.minX, probe.minY, probe.minZ);
        BlockPos max = BlockPos.containing(probe.maxX, probe.maxY, probe.maxZ);
        Vector3f best = null;
        float bestLength = Float.POSITIVE_INFINITY;
        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos);
            if (shape.isEmpty()) {
                continue;
            }
            AABB box = shape.bounds().move(pos).inflate(radius);
            if (!box.contains(point.x, point.y, point.z)) {
                continue;
            }
            double left = point.x - box.minX;
            double right = box.maxX - point.x;
            double down = point.y - box.minY;
            double up = box.maxY - point.y;
            double back = point.z - box.minZ;
            double front = box.maxZ - point.z;
            double minDistance = Math.min(Math.min(Math.min(left, right),
                    Math.min(down, up)), Math.min(back, front));

            Vector3f push = new Vector3f();
            if (minDistance == left) {
                push.x = (float) -(left + 1.0e-4);
            } else if (minDistance == right) {
                push.x = (float) (right + 1.0e-4);
            } else if (minDistance == down) {
                push.y = (float) -(down + 1.0e-4);
            } else if (minDistance == up) {
                push.y = (float) (up + 1.0e-4);
            } else if (minDistance == back) {
                push.z = (float) -(back + 1.0e-4);
            } else {
                push.z = (float) (front + 1.0e-4);
            }
            float length = push.length();
            if (length < bestLength) {
                bestLength = length;
                best = push;
            }
        }
        return best;
    }

    /** The equilibrium direction in world space, as used by the spring term. */
    private static Vector3f equilibriumWorldDir(PhysBone bone, Matrix4f worldMat) {
        Matrix4f equilibRotation = new Matrix4f()
                .rotateY((float) Math.toRadians(-90))
                .mul(vecToRotMat(new Vector3f(-bone.equilibrium.x,
                        -bone.equilibrium.y, -bone.equilibrium.z)));
        Matrix4f relativeDirMat = new Matrix4f(worldMat).mul(equilibRotation);
        return relativeDirMat.transformDirection(new Vector3f(0, 0, -1)).normalize();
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
        float parentPivotX = bone.part.customization.pivot.x;
        float parentPivotY = bone.part.customization.pivot.y;
        float parentPivotZ = bone.part.customization.pivot.z;
        float rotModX = bone.rotMod.x;
        float rotModY = bone.rotMod.y;
        float rotModZ = bone.rotMod.z;
        float rollMod = bone.rollMod;

        Matrix4f op = scratchChildOp;
        Matrix4f tmp = scratchChildTmp;

        for (FiguraModelPart child : bone.part.children) {
            if (!isVisible(child)) {
                continue;
            }
            String id = child.name == null ? "" : child.name;
            if (id.equals("PB_Debug_Pivot") || id.equals("PB_Debug_SpringForce")) {
                continue;
            }

            Vector3f pivot = scratchChildPivot.set(child.customization.pivot);
            Vector3f rot = scratchChildRot.set(child.customization.rotation);
            boolean applyRotation = !id.equals("PB_Debug_Direction")
                    && !id.equals("PB_Debug_NodeRadius");

            // Constant part:
            //   Ry(-90) * K * T(-parentPivot) * T(pivot) * R(childRot) * T(-pivot)
            // rebuilt only when one of its inputs changes.
            PhysBone.ChildTransform cache = bone.childTransforms.get(child);
            if (cache == null) {
                cache = new PhysBone.ChildTransform();
                bone.childTransforms.put(child, cache);
            }
            if (!cache.valid
                    || cache.parentPivotX != parentPivotX
                    || cache.parentPivotY != parentPivotY
                    || cache.parentPivotZ != parentPivotZ
                    || cache.pivotX != pivot.x
                    || cache.pivotY != pivot.y
                    || cache.pivotZ != pivot.z
                    || cache.rotX != rot.x
                    || cache.rotY != rot.y
                    || cache.rotZ != rot.z
                    || cache.rotModX != rotModX
                    || cache.rotModY != rotModY
                    || cache.rotModZ != rotModZ
                    || cache.rollMod != rollMod
                    || cache.applyRotation != applyRotation) {
                Matrix4f c = cache.constant.identity();
                op.identity().translate(-pivot.x, -pivot.y, -pivot.z);
                c = left(c, op, tmp);
                op.identity().rotateZ((float) Math.toRadians(rot.z))
                        .rotateY((float) Math.toRadians(rot.y))
                        .rotateX((float) Math.toRadians(rot.x));
                c = left(c, op, tmp);
                op.identity().translate(pivot.x, pivot.y, pivot.z);
                c = left(c, op, tmp);
                op.identity().translate(-parentPivotX, -parentPivotY, -parentPivotZ);
                c = left(c, op, tmp);
                if (applyRotation) {
                    op.identity().rotateZ((float) Math.toRadians(rotModZ));
                    c = left(c, op, tmp);
                    op.identity().rotateY((float) Math.toRadians(rotModY));
                    c = left(c, op, tmp);
                    op.identity().rotateX((float) Math.toRadians(rotModX));
                    c = left(c, op, tmp);
                    op.identity().rotateY((float) Math.toRadians(rollMod));
                    c = left(c, op, tmp);
                }
                op.identity().rotateY((float) Math.toRadians(-90f));
                c = left(c, op, tmp);

                cache.parentPivotX = parentPivotX;
                cache.parentPivotY = parentPivotY;
                cache.parentPivotZ = parentPivotZ;
                cache.pivotX = pivot.x;
                cache.pivotY = pivot.y;
                cache.pivotZ = pivot.z;
                cache.rotX = rot.x;
                cache.rotY = rot.y;
                cache.rotZ = rot.z;
                cache.rotModX = rotModX;
                cache.rotModY = rotModY;
                cache.rotModZ = rotModZ;
                cache.rollMod = rollMod;
                cache.applyRotation = applyRotation;
                cache.valid = true;
            }

            // Per-frame: T(parentPivot) * Rz(yaw) * Rx(pitch) * constant
            op.identity().rotateZ((float) Math.toRadians(yaw))
                    .rotateX((float) Math.toRadians(pitch));
            op.mul(cache.constant, tmp);
            scratchChildMatrix.identity()
                    .translate(parentPivotX, parentPivotY, parentPivotZ)
                    .mul(tmp);

            child.customization.setMatrix(scratchChildMatrix);
        }
    }

    // ------------------------------------------------------------------
    //  helpers
    // ------------------------------------------------------------------

    /** @return {@code op * current} written back into {@code current}. */
    private static Matrix4f left(Matrix4f current, Matrix4f op, Matrix4f tmp) {
        op.mul(current, tmp);
        return current.set(tmp);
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
