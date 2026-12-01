package it.itzcrih.espoty.ui.anim;

/** Frame clock shared by every animation: call {@link #begin()} once per rendered frame. */
public final class Frame {
    private static long id;
    private static long lastNanos;
    private static float dt = 1.0f / 60.0f;
    private static long nowMs = System.currentTimeMillis();

    private Frame() {}

    public static void begin() {
        long n = System.nanoTime();
        if (lastNanos != 0) {
            float d = (n - lastNanos) / 1.0e9f;
            // HUD, world and screen all call begin() in the same game frame: only the first one counts,
            // otherwise everything drawn later in the frame would see a near-zero delta and crawl.
            if (d < 0.004f) return;
            dt = Math.min(0.1f, d);
        }
        lastNanos = n;
        nowMs = System.currentTimeMillis();
        id++;
    }

    public static long id() {
        return id;
    }

    public static float dt() {
        return dt;
    }

    public static long now() {
        return nowMs;
    }

    /** Seconds since start-up as a float, handy for continuous motion. */
    public static float time() {
        return (System.nanoTime() / 1_000_000L % 10_000_000L) / 1000.0f;
    }
}
