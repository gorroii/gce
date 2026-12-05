package org.gradezk.gce.figura.animation;

import org.gradezk.gce.figura.model.FiguraModelPart;
import org.joml.Vector3f;

import java.util.List;

/** An animation channel targeting a single model part. */
public final class AnimationTrack {

    public final FiguraModelPart target;
    public final TransformType type;
    public final List<Keyframe> keyframes;

    public AnimationTrack(FiguraModelPart target, TransformType type, List<Keyframe> keyframes) {
        this.target = target;
        this.type = type;
        this.keyframes = keyframes;
    }

    public Vector3f evaluate(float time) {
        if (keyframes.isEmpty()) {
            return null;
        }
        Keyframe first = keyframes.get(0);
        if (time <= first.time) {
            return new Vector3f(first.pre);
        }
        for (int i = 0; i < keyframes.size() - 1; i++) {
            Keyframe a = keyframes.get(i);
            Keyframe b = keyframes.get(i + 1);
            if (time >= a.time && time < b.time) {
                float span = b.time - a.time;
                float u = span <= 0 ? 0 : (time - a.time) / span;
                Vector3f end = a.end != null ? a.end : b.pre;
                return interpolate(a, u, end);
            }
        }
        return new Vector3f(keyframes.get(keyframes.size() - 1).pre);
    }

    private static Vector3f interpolate(Keyframe a, float u, Vector3f end) {
        switch (a.interpolation) {
            case STEP:
                return new Vector3f(a.pre);
            case BEZIER: {
                // Smooth cubic fallback; bezier handles are baked into values in
                // Blockbench exports for most models.
                float t = u * u * (3 - 2 * u);
                return new Vector3f(a.pre).lerp(end, t);
            }
            case CATMULLROM: {
                float t = u * u * (3 - 2 * u);
                return new Vector3f(a.pre).lerp(end, t);
            }
            case LINEAR:
            default:
                return new Vector3f(a.pre).lerp(end, u);
        }
    }
}
