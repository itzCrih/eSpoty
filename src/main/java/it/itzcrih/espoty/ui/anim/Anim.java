package it.itzcrih.espoty.ui.anim;

import it.itzcrih.espoty.config.ModConfig;

/**
 * A value that glides towards its target (critically damped, frame-rate independent).
 * {@link #get()} advances it using the current frame's delta, so it can be read anywhere while drawing.
 */
public final class Anim {
    /** Global pace: every animation runs this much snappier than its nominal speed. */
    private static final float SPEED_UP = 1.4f;

    private float value;
    private float target;
    private float speed;
    private long last = 0L;

    public Anim(float value, float speed) {
        this.value = value;
        this.target = value;
        this.speed = speed;
    }

    public Anim(float value) {
        this(value, 12.0f);
    }

    public Anim speed(float speed) {
        this.speed = speed;
        return this;
    }

    /** Sets the target and returns the current (advanced) value. */
    public float to(float target) {
        this.target = target;
        return get();
    }

    public float to(boolean on) {
        return to(on ? 1.0f : 0.0f);
    }

    public void snap(float v) {
        value = target = v;
    }

    public float target() {
        return target;
    }

    public float get() {
        // each Anim keeps its own clock, so it runs at the right pace however often it is read per frame
        long n = System.nanoTime();
        float dt = last == 0L ? 0.0f : Math.min(0.1f, (n - last) / 1.0e9f);
        last = n;
        if (!ModConfig.get().animations) {
            value = target;
        } else if (dt > 0.0f) {
            value += (target - value) * (1.0f - (float) Math.exp(-speed * SPEED_UP * dt));
            if (Math.abs(target - value) < 0.0005f) value = target;
        }
        return value;
    }

    public boolean settled() {
        return get() == target;
    }
}
