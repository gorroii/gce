package org.gradezk.gce.figura.physics;

import org.joml.Vector3f;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Parameters for a physbone.
 *
 * <p>Presets are looked up by name so new ones can be added without touching
 * the simulation. A model can request one with a {@code *.physics.json}
 * sidecar ({@code "preset": "tail"}) or by naming a group
 * {@code PhysBone_<preset>} (for example {@code PhysBone_tail}).</p>
 */
public final class PhysBonePreset {

    private static final Map<String, Supplier<PhysBonePreset>> REGISTRY = new LinkedHashMap<>();

    static {
        register("standard", PhysBonePreset::standard);
        register("physbone", PhysBonePreset::standard);
        register("boob", PhysBonePreset::boob);
        register("physboob", PhysBonePreset::boob);
        register("tail", PhysBonePreset::tail);
        register("hair", PhysBonePreset::hair);
        register("skirt", PhysBonePreset::skirt);
        register("cape", PhysBonePreset::cape);
    }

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
    public boolean worldCollision = false;
    public float collisionRadius = 0.1f;

    public static PhysBonePreset standard() {
        return new PhysBonePreset();
    }

    /** The "physBoob" preset shipped by PhysboneAPI. */
    public static PhysBonePreset boob() {
        PhysBonePreset p = new PhysBonePreset();
        p.mass = 2f;
        p.airResistance = 0.5f;
        p.equilibrium.set(0, 0, -1);
        p.springForce = 200f;
        p.rotMod.set(-90, 0, 0);
        p.nodeRadius = 0f;
        return p;
    }

    /**
     * Soft hanging chain, used by tails. Gravity does most of the work; the
     * low mass and moderate air resistance keep the motion readable.
     */
    public static PhysBonePreset tail() {
        PhysBonePreset p = new PhysBonePreset();
        p.mass = 1.1f;
        p.gravity = -6.3f;
        p.airResistance = 2.6f;
        p.simSpeed = 0.72f;
        p.springForce = 16f;
        p.bounce = 0.35f;
        p.bodyCollision = true;
        p.worldCollision = true;
        p.collisionRadius = 0.1f;
        return p;
    }

    /** Light hair strands: fast, floaty and quick to settle. */
    public static PhysBonePreset hair() {
        PhysBonePreset p = new PhysBonePreset();
        p.mass = 0.55f;
        p.gravity = -5.5f;
        p.airResistance = 0.55f;
        p.simSpeed = 1.2f;
        p.bounce = 0.45f;
        return p;
    }

    /** Heavier cloth panels such as skirts. */
    public static PhysBonePreset skirt() {
        PhysBonePreset p = new PhysBonePreset();
        p.mass = 1.1f;
        p.gravity = -6.5f;
        p.airResistance = 0.45f;
        p.simSpeed = 1f;
        p.bounce = 0.4f;
        return p;
    }

    /** Slow, airy cape motion. */
    public static PhysBonePreset cape() {
        PhysBonePreset p = new PhysBonePreset();
        p.mass = 1.3f;
        p.gravity = -4f;
        p.airResistance = 0.7f;
        p.simSpeed = 0.9f;
        p.bounce = 0.35f;
        return p;
    }

    /** Adds (or replaces) a named preset. Names are case/punctuation insensitive. */
    public static synchronized void register(String name, Supplier<PhysBonePreset> factory) {
        if (name != null && factory != null) {
            REGISTRY.put(normalize(name), factory);
        }
    }

    /** Returns the named preset, or {@code null} when the name is unknown. */
    public static synchronized PhysBonePreset byName(String name) {
        Supplier<PhysBonePreset> factory = name == null ? null : REGISTRY.get(normalize(name));
        return factory == null ? null : factory.get();
    }

    public static PhysBonePreset byNameOrDefault(String name) {
        PhysBonePreset preset = byName(name);
        return preset == null ? standard() : preset;
    }

    private static String normalize(String name) {
        return name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }
}
