package org.gradezk.gce.figura.physics;

import org.joml.Vector3f;

/** Parameters for a physbone. */
public final class PhysBonePreset {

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
}
