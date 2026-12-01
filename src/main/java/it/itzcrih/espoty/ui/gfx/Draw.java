package it.itzcrih.espoty.ui.gfx;

/**
 * Shapes and text built on {@link Gfx}: anti-aliased rounded rectangles (corners come from a linear
 * filtered circle texture), gradients, outlines, soft shadows, glows, arcs and sized text.
 */
public final class Draw {
    private Draw() {}

    /** Distance from the top of a text line to the visual middle of its capitals (per unit of size). */
    public static final float TEXT_MID = 4.0f;
    public static final float LINE = 9.0f;

    // ------------------------------------------------------------------ rectangles

    public static void rect(Gfx g, float x, float y, float w, float h, int argb) {
        if (w <= 0 || h <= 0 || Col.alpha(argb) == 0) return;
        g.fill(x, y, w, h, argb);
    }

    public static void round(Gfx g, float x, float y, float w, float h, float r, int argb) {
        if (w <= 0 || h <= 0 || Col.alpha(argb) == 0) return;
        r = Math.min(r, Math.min(w, h) * 0.5f);
        if (r < 0.35f) {
            g.fill(x, y, w, h, argb);
            return;
        }
        g.fill(x + r, y, w - 2 * r, h, argb);
        if (h > 2 * r) {
            g.fill(x, y + r, r, h - 2 * r, argb);
            g.fill(x + w - r, y + r, r, h - 2 * r, argb);
        }
        corners(g, Tex.CIRCLE, x, y, w, h, r, argb, argb, argb, argb);
    }

    private static void corners(Gfx g, Tex t, float x, float y, float w, float h, float r, int tl, int tr, int bl, int br) {
        float hw = t.width * 0.5f, hh = t.height * 0.5f;
        g.blit(t, x, y, r, r, 0, 0, hw, hh, tl);
        g.blit(t, x + w - r, y, r, r, hw, 0, t.width, hh, tr);
        g.blit(t, x, y + h - r, r, r, 0, hh, hw, t.height, bl);
        g.blit(t, x + w - r, y + h - r, r, r, hw, hh, t.width, t.height, br);
    }

    /** Rounded rectangle with a horizontal gradient (left colour to right colour). */
    public static void roundH(Gfx g, float x, float y, float w, float h, float r, int left, int right) {
        if (left == right) {
            round(g, x, y, w, h, r, left);
            return;
        }
        if (w <= 0 || h <= 0) return;
        r = Math.min(r, Math.min(w, h) * 0.5f);
        if (r >= 0.35f) {
            if (h > 2 * r) {
                g.fill(x, y + r, r, h - 2 * r, left);
                g.fill(x + w - r, y + r, r, h - 2 * r, right);
            }
            corners(g, Tex.CIRCLE, x, y, w, h, r, left, right, left, right);
        } else {
            r = 0;
        }
        float mw = w - 2 * r;
        int n = Math.max(1, Math.min(96, (int) Math.ceil(mw / 2.0f)));
        float sw = mw / n;
        for (int i = 0; i < n; i++) {
            float t = (i + 0.5f) / n;
            g.fill(x + r + i * sw, y, sw, h, Col.mix(left, right, t));
        }
    }

    /** Rounded rectangle with a vertical gradient. */
    public static void roundV(Gfx g, float x, float y, float w, float h, float r, int top, int bottom) {
        if (top == bottom) {
            round(g, x, y, w, h, r, top);
            return;
        }
        if (w <= 0 || h <= 0) return;
        r = Math.min(r, Math.min(w, h) * 0.5f);
        if (r >= 0.35f) {
            g.fill(x + r, y, w - 2 * r, r, top);
            g.fill(x + r, y + h - r, w - 2 * r, r, bottom);
            corners(g, Tex.CIRCLE, x, y, w, h, r, top, top, bottom, bottom);
        } else {
            r = 0;
        }
        if (h - 2 * r > 0) g.gradientV(x, y + r, w, h - 2 * r, top, bottom);
    }

    /** Outline of a rounded rectangle. */
    public static void outline(Gfx g, float x, float y, float w, float h, float r, float th, int argb) {
        if (w <= 0 || h <= 0 || Col.alpha(argb) == 0) return;
        r = Math.min(r, Math.min(w, h) * 0.5f);
        if (r < 1.0f) {
            g.fill(x, y, w, th, argb);
            g.fill(x, y + h - th, w, th, argb);
            g.fill(x, y + th, th, h - 2 * th, argb);
            g.fill(x + w - th, y + th, th, h - 2 * th, argb);
            return;
        }
        float ratio = th / r;
        Tex ring = ratio < 0.11f ? Tex.RING_THIN : (ratio < 0.2f ? Tex.RING : Tex.RING_THICK);
        g.fill(x + r, y, w - 2 * r, th, argb);
        g.fill(x + r, y + h - th, w - 2 * r, th, argb);
        if (h > 2 * r) {
            g.fill(x, y + r, th, h - 2 * r, argb);
            g.fill(x + w - th, y + r, th, h - 2 * r, argb);
        }
        corners(g, ring, x, y, w, h, r, argb, argb, argb, argb);
    }

    /** Soft drop shadow around a rectangle; {@code size} is how far it spreads. */
    public static void shadow(Gfx g, float x, float y, float w, float h, float size, float alpha) {
        if (alpha <= 0.01f) return;
        int c = Col.a(0x000000, alpha);
        float e = size;
        float cs = size * 2.0f;
        float bx = x - e, by = y - e + size * 0.35f, bw = w + 2 * e, bh = h + 2 * e;
        Tex t = Tex.SHADOW;
        float hw = 64, hh = 64;
        cs = Math.min(cs, Math.min(bw, bh) * 0.5f);
        g.blit(t, bx, by, cs, cs, 0, 0, hw, hh, c);
        g.blit(t, bx + bw - cs, by, cs, cs, hw, 0, 128, hh, c);
        g.blit(t, bx, by + bh - cs, cs, cs, 0, hh, hw, 128, c);
        g.blit(t, bx + bw - cs, by + bh - cs, cs, cs, hw, hh, 128, 128, c);
        g.blit(t, bx + cs, by, bw - 2 * cs, cs, 63, 0, 65, hh, c);
        g.blit(t, bx + cs, by + bh - cs, bw - 2 * cs, cs, 63, hh, 65, 128, c);
        g.blit(t, bx, by + cs, cs, bh - 2 * cs, 0, 63, hw, 65, c);
        g.blit(t, bx + bw - cs, by + cs, cs, bh - 2 * cs, hw, 63, 128, 65, c);
        g.fill(bx + cs, by + cs, bw - 2 * cs, bh - 2 * cs, c);
    }

    public static void circle(Gfx g, float cx, float cy, float rad, int argb) {
        if (rad <= 0 || Col.alpha(argb) == 0) return;
        g.blit(Tex.CIRCLE, cx - rad, cy - rad, rad * 2, rad * 2, 0, 0, 128, 128, argb);
    }

    public static void ring(Gfx g, float cx, float cy, float rad, int argb) {
        if (rad <= 0 || Col.alpha(argb) == 0) return;
        g.blit(Tex.RING, cx - rad, cy - rad, rad * 2, rad * 2, 0, 0, 128, 128, argb);
    }

    public static void glow(Gfx g, float cx, float cy, float rw, float rh, int argb) {
        if (rw <= 0 || rh <= 0 || Col.alpha(argb) == 0) return;
        g.blit(Tex.GLOW, cx - rw, cy - rh, rw * 2, rh * 2, 0, 0, 128, 128, argb);
    }

    /** Horizontal fade: colour at full alpha on the left, transparent on the right (or reversed). */
    public static void fadeH(Gfx g, float x, float y, float w, float h, int argb, boolean reversed) {
        if (w <= 0 || h <= 0 || Col.alpha(argb) == 0) return;
        if (reversed) g.blit(Tex.RAMP, x, y, w, h, 256, 0, 0, 4, argb);
        else g.blit(Tex.RAMP, x, y, w, h, 0, 0, 256, 4, argb);
    }

    public static void icon(Gfx g, Tex icon, float x, float y, float size, int argb) {
        if (size <= 0 || Col.alpha(argb) < 3) return;
        g.blit(icon, x, y, size, size, 0, 0, icon.width, icon.height, argb);
    }

    public static void iconC(Gfx g, Tex icon, float cx, float cy, float size, int argb) {
        icon(g, icon, cx - size * 0.5f, cy - size * 0.5f, size, argb);
    }

    /** An arc made of round dots; {@code from} and {@code frac} are fractions of a turn from 12 o'clock. */
    public static void arc(Gfx g, float cx, float cy, float rad, float th, float from, float frac, int argb) {
        if (frac <= 0.001f || Col.alpha(argb) == 0) return;
        frac = Math.min(1.0f, frac);
        double len = Math.PI * 2 * rad * frac;
        int n = Math.max(2, (int) Math.ceil(len / Math.max(0.35f, th * 0.3f)));
        for (int i = 0; i <= n; i++) {
            double a = (from + frac * i / (double) n) * Math.PI * 2 - Math.PI / 2;
            circle(g, cx + (float) Math.cos(a) * rad, cy + (float) Math.sin(a) * rad, th * 0.5f, argb);
        }
    }

    // ------------------------------------------------------------------ text

    public static float text(Gfx g, String s, float x, float y, float size, int argb, UiFont font, boolean shadow) {
        if (s == null || s.isEmpty()) return 0;
        if (Col.alpha(argb) < 8) return g.width(s, font) * size;
        if (size == 1.0f) {
            g.text(s, x, y, argb, font, shadow);
        } else {
            g.push();
            g.translate(x, y);
            g.scale(size, size);
            g.text(s, 0, 0, argb, font, shadow);
            g.pop();
        }
        return g.width(s, font) * size;
    }

    public static float width(Gfx g, String s, float size, UiFont font) {
        if (s == null || s.isEmpty()) return 0;
        return g.width(s, font) * size;
    }

    /** Text whose capitals are vertically centred on cy. */
    public static float textMid(Gfx g, String s, float x, float cy, float size, int argb, UiFont font, boolean shadow) {
        return text(g, s, x, cy - TEXT_MID * size, size, argb, font, shadow);
    }

    public static void textCentered(Gfx g, String s, float cx, float cy, float size, int argb, UiFont font, boolean shadow) {
        float w = width(g, s, size, font);
        text(g, s, cx - w * 0.5f, cy - TEXT_MID * size, size, argb, font, shadow);
    }

    public static void textRight(Gfx g, String s, float rx, float cy, float size, int argb, UiFont font, boolean shadow) {
        float w = width(g, s, size, font);
        text(g, s, rx - w, cy - TEXT_MID * size, size, argb, font, shadow);
    }

    /** Shortens the string with an ellipsis so it fits in maxW. */
    public static String ellipsize(Gfx g, String s, float maxW, float size, UiFont font) {
        if (s == null) return "";
        if (width(g, s, size, font) <= maxW) return s;
        String dots = "…";
        int lo = 0, hi = s.length();
        while (lo < hi) {
            int mid = (lo + hi + 1) / 2;
            if (width(g, s.substring(0, mid) + dots, size, font) <= maxW) lo = mid;
            else hi = mid - 1;
        }
        return s.substring(0, lo).trim() + dots;
    }

    /** Splits text into lines no wider than maxW. */
    public static java.util.List<String> wrap(Gfx g, String s, float maxW, float size, UiFont font) {
        java.util.List<String> out = new java.util.ArrayList<>();
        if (s == null || s.isEmpty()) return out;
        StringBuilder line = new StringBuilder();
        for (String word : s.split(" ")) {
            String candidate = line.length() == 0 ? word : line + " " + word;
            if (width(g, candidate, size, font) <= maxW || line.length() == 0) {
                line.setLength(0);
                line.append(candidate);
            } else {
                out.add(line.toString());
                line.setLength(0);
                line.append(word);
            }
        }
        if (line.length() > 0) out.add(line.toString());
        return out;
    }
}
