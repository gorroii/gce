package org.gradezk.gce.figura.physics;

import org.gradezk.gce.figura.model.FiguraModelPart;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

/** Runtime state of one physbone. Mirrors PhysboneAPI 2.3's defaults. */
public final class PhysBone {

    public final String id;
    public final FiguraModelPart part;

    public float mass = 1f;
    public float length = 16f;
    public float gravity = -9.81f;
    public float airResistance = 0.1f;
    public float simSpeed = 1f;
    public final Vector3f equilibrium = new Vector3f(0, -1, 0);
    public float springForce = 0f;
    public final Vector3f force = new Vector3f();
    public final Vector3f rotMod = new Vector3f();
    public final Vector3f vecMod = new Vector3f(1, 1, 1);
    public float rollMod = 0f;
    public float nodeStart = 0f;
    public float nodeEnd = 16f;
    public float nodeDensity = 1f;
    public float nodeRadius = 0f;
    public float bounce = 0.75f;
    /** Enables collision with the procedurally generated player-body boxes. */
    public boolean bodyCollision = false;
    /** Enables collision with world block shapes. */
    public boolean worldCollision = false;
    /** Probe radius for world collision, in blocks. */
    public float collisionRadius = 0.1f;

    public final Set<String> colliderBlacklist = new HashSet<>();
    /**
     * Bit {@code i} is set when {@code colliders[i].id} is in
     * {@link #colliderBlacklist}. Precomputed once at scan time because the
     * collider list never changes at runtime.
     */
    public long colliderBlacklistMask = 0L;

    /**
     * Cached constant part of each child's matrix in {@code applyChildren}.
     * Only the solved pitch/yaw change per frame; everything else is rebuilt
     * only when a pivot/rotation actually changes (usually never, sometimes
     * via animation). This removes ~16 trig calls per child per frame.
     */
    public final Map<FiguraModelPart, ChildTransform> childTransforms =
            new IdentityHashMap<>();

    public static final class ChildTransform {
        public final Matrix4f constant = new Matrix4f();
        public float parentPivotX, parentPivotY, parentPivotZ;
        public float pivotX, pivotY, pivotZ;
        public float rotX, rotY, rotZ;
        public float rotModX, rotModY, rotModZ, rollMod;
        public boolean applyRotation;
        public boolean valid;
    }

    public final Vector3f pos = new Vector3f();
    public final Vector3f velocity = new Vector3f();
    public boolean initialized = false;
    /** Set when the last simulation step hit a collider; used by debug rendering. */
    public boolean collided = false;

    /**
     * World-space matrix of the bone part, captured in the pre-simulation pass.
     * This mirrors PhysboneAPI's {@code partToWorldMatrix()}: its origin is the
     * part pivot (plus offset pivot), not the part-local origin.
     */
    public final Matrix4f worldMatrix = new Matrix4f();
    /** World position of the part pivot, i.e. {@code worldMatrix * pivot}. */
    public final Vector3f worldBase = new Vector3f();

    public PhysBone(String id, FiguraModelPart part) {
        this.id = id;
        this.part = part;
    }

    public void applyPreset(PhysBonePreset preset) {
        this.mass = preset.mass;
        this.length = preset.length;
        this.gravity = preset.gravity;
        this.airResistance = preset.airResistance;
        this.simSpeed = preset.simSpeed;
        this.equilibrium.set(preset.equilibrium);
        this.springForce = preset.springForce;
        this.force.set(preset.force);
        this.rotMod.set(preset.rotMod);
        this.vecMod.set(preset.vecMod);
        this.rollMod = preset.rollMod;
        this.nodeStart = preset.nodeStart;
        this.nodeEnd = preset.nodeEnd;
        this.nodeDensity = preset.nodeDensity;
        this.nodeRadius = preset.nodeRadius;
        this.bounce = preset.bounce;
        this.bodyCollision = preset.bodyCollision;
        this.worldCollision = preset.worldCollision;
        this.collisionRadius = preset.collisionRadius;
    }
}
