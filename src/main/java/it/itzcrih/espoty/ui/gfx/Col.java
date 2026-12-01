package it.itzcrih.espoty.ui.gfx;

/** ARGB colour helpers. */
public final class Col {
    private Col() {}

    public static int argb(int a, int r, int g, int b) {
        return (clamp255(a) << 24) | (clamp255(r) << 16) | (clamp255(g) << 8) | clamp255(b);
    }

    /** rgb with the given alpha (0..1). */
    public static int a(int rgb, float alpha) {
        return (clamp255(Math.round(alpha * 255.0f)) << 24) | (rgb & 0xFFFFFF);
    }

    /** Multiplies the colour's own alpha by k. */
    public static int fade(int argb, float k) {
        int a = (argb >>> 24) & 255;
        return (clamp255(Math.round(a * clamp01(k))) << 24) | (argb & 0xFFFFFF);
    }

    public static int alpha(int argb) {
        return (argb >>> 24) & 255;
    }

    public static int rgb(int argb) {
        return argb & 0xFFFFFF;
    }

    /** Linear mix of two colours (alpha included). */
    public static int mix(int c1, int c2, float t) {
        t = clamp01(t);
        int a = Math.round(((c1 >>> 24) & 255) * (1 - t) + ((c2 >>> 24) & 255) * t);
        int r = Math.round(((c1 >> 16) & 255) * (1 - t) + ((c2 >> 16) & 255) * t);
        int g = Math.round(((c1 >> 8) & 255) * (1 - t) + ((c2 >> 8) & 255) * t);
        int b = Math.round((c1 & 255) * (1 - t) + (c2 & 255) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    /** Mix of the rgb parts only; the result keeps c1's alpha. */
    public static int mixRgb(int c1, int c2, float t) {
        return (c1 & 0xFF000000) | (mix(c1, c2, t) & 0xFFFFFF);
    }

    public static int hsv(float h, float s, float v) {
        return java.awt.Color.HSBtoRGB(h - (float) Math.floor(h), clamp01(s), clamp01(v)) & 0xFFFFFF;
    }

    public static float luminance(int rgb) {
        return (0.2126f * ((rgb >> 16) & 255) + 0.7152f * ((rgb >> 8) & 255) + 0.0722f * (rgb & 255)) / 255.0f;
    }

    /** A readable text colour on top of the given background. */
    public static int onColor(int rgb) {
        return luminance(rgb) > 0.6f ? 0x101114 : 0xFFFFFF;
    }

    public static int lighten(int rgb, float k) {
        return mix(rgb | 0xFF000000, 0xFFFFFFFF, k) & 0xFFFFFF;
    }

    public static int darken(int rgb, float k) {
        return mix(rgb | 0xFF000000, 0xFF000000, k) & 0xFFFFFF;
    }

    public static float clamp01(float v) {
        return v < 0 ? 0 : (v > 1 ? 1 : v);
    }

    private static int clamp255(int v) {
        return v < 0 ? 0 : (v > 255 ? 255 : v);
    }

    public static String hex(int rgb) {
        return String.format("#%06X", rgb & 0xFFFFFF);
    }

    /** Parses "#RRGGBB" / "RRGGBB" / "#RGB"; returns -1 when invalid. */
    public static int parseHex(String s) {
        if (s == null) return -1;
        s = s.trim();
        if (s.startsWith("#")) s = s.substring(1);
        if (s.length() == 3) {
            s = "" + s.charAt(0) + s.charAt(0) + s.charAt(1) + s.charAt(1) + s.charAt(2) + s.charAt(2);
        }
        if (s.length() != 6) return -1;
        try {
            return Integer.parseInt(s, 16);
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
