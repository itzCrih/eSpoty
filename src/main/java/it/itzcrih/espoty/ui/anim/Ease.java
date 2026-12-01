package it.itzcrih.espoty.ui.anim;

/** Easing curves (input and output 0..1). */
public final class Ease {
    private Ease() {}

    public static float clamp(float t) {
        return t < 0 ? 0 : (t > 1 ? 1 : t);
    }

    public static float outCubic(float t) {
        t = clamp(t);
        float q = 1 - t;
        return 1 - q * q * q;
    }

    public static float outQuart(float t) {
        t = clamp(t);
        float q = 1 - t;
        return 1 - q * q * q * q;
    }

    public static float inOutCubic(float t) {
        t = clamp(t);
        return t < 0.5f ? 4 * t * t * t : 1 - (float) Math.pow(-2 * t + 2, 3) / 2;
    }

    /** Overshoots a little before settling (pop-in). */
    public static float outBack(float t) {
        t = clamp(t);
        float c1 = 1.70158f, c3 = c1 + 1;
        float p = t - 1;
        return 1 + c3 * p * p * p + c1 * p * p;
    }

    public static float outElastic(float t) {
        t = clamp(t);
        if (t == 0 || t == 1) return t;
        return (float) (Math.pow(2, -10 * t) * Math.sin((t * 10 - 0.75) * (2 * Math.PI / 3)) + 1);
    }

    public static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }
}
