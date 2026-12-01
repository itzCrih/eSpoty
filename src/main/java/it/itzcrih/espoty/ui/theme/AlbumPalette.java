package it.itzcrih.espoty.ui.theme;

import java.awt.image.BufferedImage;

/**
 * Colours picked from the current album art: a vivid accent (saturation-weighted average of the
 * colourful pixels, like BetterClient's media player), a second distinct colour, and a dark tone for backdrops.
 */
public final class AlbumPalette {
    private static volatile int vivid = Theme.SPOTIFY_GREEN, second = 0xFFFFFF, dark = 0x101216;
    private static volatile boolean active;
    private static volatile String source = "";

    private AlbumPalette() {}

    public static boolean active() {
        return active;
    }

    public static int vivid() {
        return vivid;
    }

    public static int second() {
        return second;
    }

    public static int dark() {
        return dark;
    }

    public static String source() {
        return source;
    }

    public static void clear() {
        active = false;
        source = "";
    }

    /** Result of analysing one image (computed off-thread, applied when that cover becomes current). */
    public static final class Colors {
        public final int vivid, second, dark;
        public final boolean ok;

        Colors(int vivid, int second, int dark, boolean ok) {
            this.vivid = vivid;
            this.second = second;
            this.dark = dark;
            this.ok = ok;
        }
    }

    public static void apply(String url, Colors c) {
        if (c == null || !c.ok) {
            active = false;
            source = url == null ? "" : url;
            return;
        }
        vivid = c.vivid;
        second = c.second;
        dark = c.dark;
        active = true;
        source = url == null ? "" : url;
    }

    public static Colors analyse(BufferedImage img) {
        try {
            int w = img.getWidth(), h = img.getHeight();
            int step = Math.max(1, Math.min(w, h) / 48);
            double sr = 0, sg = 0, sb = 0, sw = 0;
            double dr = 0, dg = 0, db = 0, dn = 0;
            float[] hsb = new float[3];
            for (int y = 0; y < h; y += step) {
                for (int x = 0; x < w; x += step) {
                    int p = img.getRGB(x, y);
                    int r = (p >> 16) & 255, g = (p >> 8) & 255, b = p & 255;
                    dr += r; dg += g; db += b; dn++;
                    int mx = Math.max(r, Math.max(g, b)), mn = Math.min(r, Math.min(g, b));
                    if (mx < 40) continue;
                    double sat = (mx - mn) / (double) mx, val = mx / 255.0;
                    double wt = sat * sat * (0.25 + val);
                    sr += r * wt; sg += g * wt; sb += b * wt; sw += wt;
                }
            }
            int avg = dn > 0 ? ((int) (dr / dn) << 16) | ((int) (dg / dn) << 8) | (int) (db / dn) : 0x202020;
            java.awt.Color.RGBtoHSB((avg >> 16) & 255, (avg >> 8) & 255, avg & 255, hsb);
            int darkTone = java.awt.Color.HSBtoRGB(hsb[0], Math.min(0.7f, hsb[1] * 1.1f), 0.16f) & 0xFFFFFF;
            if (sw <= 2.0) {
                return new Colors(Theme.SPOTIFY_GREEN, 0xFFFFFF, darkTone, false);
            }
            java.awt.Color.RGBtoHSB((int) (sr / sw), (int) (sg / sw), (int) (sb / sw), hsb);
            if (hsb[1] <= 0.12f) {
                return new Colors(Theme.SPOTIFY_GREEN, 0xFFFFFF, darkTone, false);
            }
            float hue = hsb[0];
            int v = java.awt.Color.HSBtoRGB(hue, Math.min(0.85f, Math.max(0.5f, hsb[1])), Math.max(0.92f, hsb[2])) & 0xFFFFFF;

            // second colour: the most saturated pixel whose hue is far from the vivid one
            double best = -1;
            int sec = -1;
            for (int y = 0; y < h; y += step) {
                for (int x = 0; x < w; x += step) {
                    int p = img.getRGB(x, y);
                    java.awt.Color.RGBtoHSB((p >> 16) & 255, (p >> 8) & 255, p & 255, hsb);
                    if (hsb[2] < 0.25f || hsb[1] < 0.2f) continue;
                    float dh = Math.abs(hsb[0] - hue);
                    dh = Math.min(dh, 1 - dh);
                    double score = dh * 2.0 + hsb[1] * 0.6 + hsb[2] * 0.3;
                    if (dh > 0.08f && score > best) {
                        best = score;
                        sec = java.awt.Color.HSBtoRGB(hsb[0], Math.min(0.8f, hsb[1]), Math.max(0.85f, hsb[2])) & 0xFFFFFF;
                    }
                }
            }
            if (sec < 0) {
                sec = java.awt.Color.HSBtoRGB(hue + 0.08f, 0.45f, 1.0f) & 0xFFFFFF;
            }
            return new Colors(v, sec, darkTone, true);
        } catch (Throwable t) {
            return new Colors(Theme.SPOTIFY_GREEN, 0xFFFFFF, 0x101216, false);
        }
    }
}
