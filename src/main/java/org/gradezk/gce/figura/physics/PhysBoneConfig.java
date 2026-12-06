package org.gradezk.gce.figura.physics;

import java.util.HashMap;
import java.util.Map;

/**
 * Optional per-model Physbone setup. This lets a model carry the settings that
 * would normally be applied by a Figura Lua script (e.g. an explicit
 * {@code newPhysBone} call or {@code setNodeDensity(0)}) without executing Lua.
 *
 * <p>Values are keyed by the Lua setter name in lower case, e.g.
 * {@code length}, {@code noddedensity}, {@code vecmod}.</p>
 */
public final class PhysBoneConfig {

    public final String part;
    public String preset = "physBone";
    /** Create a bone even when the part name does not start with a preset prefix. */
    public boolean create = false;
    /**
     * Opt-in to chain inference (next child group supplies length/rest
     * direction, and the inferred direction becomes the spring equilibrium).
     * Off by default so existing rope/breast models keep their old behaviour.
     */
    public boolean chain = false;
    public final Map<String, float[]> values = new HashMap<>();

    public PhysBoneConfig(String part) {
        this.part = part;
    }
}
