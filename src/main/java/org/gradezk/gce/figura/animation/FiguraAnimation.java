package org.gradezk.gce.figura.animation;

import java.util.ArrayList;
import java.util.List;

/** A parsed Blockbench animation. */
public final class FiguraAnimation {

    public final String name;
    public final boolean loop;
    public final boolean override;
    public float length;
    public final List<AnimationTrack> tracks = new ArrayList<>();

    public FiguraAnimation(String name, boolean loop, boolean override, float length) {
        this.name = name;
        this.loop = loop;
        this.override = override;
        this.length = length;
    }

    public void apply(float time) {
        for (AnimationTrack track : tracks) {
            var value = track.evaluate(time);
            if (value == null) {
                continue;
            }
            switch (track.type) {
                case POSITION ->
                        track.target.customization.setAnimPos(-value.x, value.y, value.z);
                case ROTATION, GLOBAL_ROT ->
                        track.target.customization.setAnimRot(-value.x, -value.y, value.z);
                case SCALE ->
                        track.target.customization.setAnimScale(value.x, value.y, value.z);
            }
        }
    }
}
