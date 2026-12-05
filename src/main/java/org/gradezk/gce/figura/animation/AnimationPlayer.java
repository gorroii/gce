package org.gradezk.gce.figura.animation;

/** Plays a single animation, advancing with render time. */
public final class AnimationPlayer {

    private FiguraAnimation animation;
    private float time;
    private boolean playing = true;

    public AnimationPlayer() {
    }

    public void setAnimation(FiguraAnimation animation) {
        this.animation = animation;
        this.time = 0;
        this.playing = animation != null;
    }

    public FiguraAnimation getAnimation() {
        return animation;
    }

    public boolean isPlaying() {
        return playing;
    }

    public void setPlaying(boolean playing) {
        this.playing = playing;
    }

    public float getTime() {
        return time;
    }

    public void tick(double deltaTicks) {
        if (!playing || animation == null) {
            return;
        }
        time += (float) deltaTicks;
        float length = Math.max(animation.length, 0.001f);
        if (time >= length) {
            if (animation.loop) {
                time %= length;
            } else {
                time = length;
                playing = false;
            }
        }
        animation.apply(time);
    }
}
