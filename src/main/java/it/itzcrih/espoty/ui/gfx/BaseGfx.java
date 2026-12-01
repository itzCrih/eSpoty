package it.itzcrih.espoty.ui.gfx;

import java.util.ArrayDeque;

/**
 * Keeps a copy of the translate / scale part of the transform so clip rectangles can be given in
 * local coordinates on every version, and intersects nested clips. Platform implementations extend it.
 */
public abstract class BaseGfx implements Gfx {
    private float tx, ty, sx = 1.0f, sy = 1.0f;

    /** Global opacity multiplier applied to everything drawn (used for fade in / out of whole screens). */
    public float alpha = 1.0f;

    /** Applies {@link #alpha} to a colour; platforms call it for every colour they draw with. */
    protected final int am(int argb) {
        if (alpha >= 0.999f) return argb;
        int a = Math.round(((argb >>> 24) & 255) * Math.max(0, alpha));
        return (a << 24) | (argb & 0xFFFFFF);
    }
    private final ArrayDeque<float[]> stack = new ArrayDeque<>();
    private final ArrayDeque<int[]> clips = new ArrayDeque<>();

    protected abstract void pushImpl();

    protected abstract void popImpl();

    protected abstract void translateImpl(float x, float y);

    protected abstract void scaleImpl(float x, float y);

    protected abstract void rotateImpl(float radians);

    /** Absolute GUI pixel rectangle. */
    protected abstract void applyScissor(int x0, int y0, int x1, int y1);

    protected abstract void clearScissor();

    @Override
    public final void push() {
        stack.push(new float[]{tx, ty, sx, sy});
        pushImpl();
    }

    @Override
    public final void pop() {
        float[] s = stack.poll();
        if (s != null) {
            tx = s[0];
            ty = s[1];
            sx = s[2];
            sy = s[3];
        }
        popImpl();
    }

    @Override
    public final void translate(float x, float y) {
        tx += x * sx;
        ty += y * sy;
        translateImpl(x, y);
    }

    @Override
    public final void scale(float x, float y) {
        sx *= x;
        sy *= y;
        scaleImpl(x, y);
    }

    @Override
    public final void rotate(float radians) {
        rotateImpl(radians);
    }

    public float absX(float x) {
        return tx + x * sx;
    }

    public float absY(float y) {
        return ty + y * sy;
    }

    public float scaleX() {
        return sx;
    }

    /** The current translate / scale, to be re-applied later with {@link #restore(float[])}. */
    public float[] snapshot() {
        return new float[]{tx, ty, sx, sy};
    }

    /** Changes the current transform into a snapshot taken earlier (call inside push / pop). */
    public void restore(float[] s) {
        translate((s[0] - tx) / sx, (s[1] - ty) / sy);
        scale(s[2] / sx, s[3] / sy);
    }

    /** Converts an absolute GUI x (e.g. the mouse) into the current local coordinates. */
    public float localX(float ax) {
        return (ax - tx) / sx;
    }

    public float localY(float ay) {
        return (ay - ty) / sy;
    }

    /** Whether an absolute point is inside the active clip rectangle (true when nothing is clipped). */
    public boolean inClip(float ax, float ay) {
        int[] c = clips.peek();
        return c == null || (ax >= c[0] && ax < c[2] && ay >= c[1] && ay < c[3]);
    }

    @Override
    public final void scissor(float x, float y, float w, float h) {
        int x0 = (int) Math.floor(absX(x)), y0 = (int) Math.floor(absY(y));
        int x1 = (int) Math.ceil(absX(x + w)), y1 = (int) Math.ceil(absY(y + h));
        int[] top = clips.peek();
        if (top != null) {
            x0 = Math.max(x0, top[0]);
            y0 = Math.max(y0, top[1]);
            x1 = Math.min(x1, top[2]);
            y1 = Math.min(y1, top[3]);
        }
        if (x1 < x0) x1 = x0;
        if (y1 < y0) y1 = y0;
        int[] r = {x0, y0, x1, y1};
        clips.push(r);
        if (top != null) clearScissor();
        applyScissor(x0, y0, x1, y1);
    }

    @Override
    public final void endScissor() {
        if (clips.poll() == null) return;
        clearScissor();
        int[] top = clips.peek();
        if (top != null) applyScissor(top[0], top[1], top[2], top[3]);
    }

    /** Called by the platform after a frame so a missing endScissor never leaks into Minecraft's UI. */
    public void finish() {
        while (!clips.isEmpty()) {
            clips.poll();
            clearScissor();
        }
        while (!stack.isEmpty()) {
            pop();
        }
    }
}
