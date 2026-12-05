package org.gradezk.gce.figura.animation;

import org.joml.Vector3f;

/** One animation keyframe. Values are raw Blockbench values. */
public final class Keyframe {

    public final float time;
    public final Interpolation interpolation;
    public final Vector3f pre;
    public final Vector3f end;
    public final Vector3f bezierLeft;
    public final Vector3f bezierRight;
    public final Vector3f bezierLeftTime;
    public final Vector3f bezierRightTime;

    public Keyframe(float time, Interpolation interpolation, Vector3f pre, Vector3f end,
                    Vector3f bezierLeft, Vector3f bezierRight,
                    Vector3f bezierLeftTime, Vector3f bezierRightTime) {
        this.time = time;
        this.interpolation = interpolation;
        this.pre = pre;
        this.end = end;
        this.bezierLeft = bezierLeft;
        this.bezierRight = bezierRight;
        this.bezierLeftTime = bezierLeftTime;
        this.bezierRightTime = bezierRightTime;
    }
}
