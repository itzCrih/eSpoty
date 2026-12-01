package it.itzcrih.espoty.ui.sky;

import it.itzcrih.espoty.config.ModConfig;
import it.itzcrih.espoty.config.ModConfig.SkyOutro;
import it.itzcrih.espoty.config.ModConfig.SkyPlacement;
import it.itzcrih.espoty.core.Playback;
import it.itzcrih.espoty.lyrics.LyricLine;
import it.itzcrih.espoty.ui.anim.Frame;
import it.itzcrih.espoty.ui.gfx.BaseGfx;
import it.itzcrih.espoty.ui.gfx.Col;
import it.itzcrih.espoty.ui.gfx.Draw;
import it.itzcrih.espoty.ui.gfx.UiFont;
import it.itzcrih.espoty.ui.theme.AlbumPalette;
import it.itzcrih.espoty.ui.theme.Theme;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Sky lyrics, after BetterClient's AirLyrics: every lyric line (or rhythmic chunk of a long line) is
 * placed in the air in front of the player, its words appear one by one with the chosen animation and
 * light up as they are sung, with glow, sparks and light rays; older lines float up and leave with the
 * chosen outro. The same engine also draws the lyrics flat on the screen.
 */
public final class SkyLyrics {
    private SkyLyrics() {}

    /** One line floating in the air. */
    static final class Ln {
        String text;
        String[] cs;
        float[] cw, cx;
        int[] ws, we;
        float[] wc;
        float w;
        UiFont font;
        double x, y, z;
        /** < 1 when a wall pulled the line closer: it shrinks so it keeps the same apparent size. */
        float near = 1.0f;
        float yaw, pitch;
        int side;
        long st, en, born, dead;
        double up;
        boolean title, note, placed;
    }

    /** Text measurement of the current target (world or screen). */
    interface Measure {
        float width(String s, UiFont f);
    }

    static final List<Ln> air = new ArrayList<>();
    private static int lastIndex = -2, lastKey = -1, sideCounter;
    private static String titleKey = "";
    private static long nextNote, lastFrame;
    private static final Random RN = new Random();
    private static float beat;
    private static long lastBeatWord = -1;
    private static boolean screenOnly;
    /** False on game versions where lyrics cannot be drawn in the 3D world: they are then shown on screen. */
    public static boolean worldSupported = true;

    // ------------------------------------------------------------------ timeline

    private static long now() {
        return Playback.position() + ModConfig.get().skyOffsetMs;
    }

    /** Spawns / retires lines for the current song position. */
    private static void tick(Measure m) {
        ModConfig cfg = ModConfig.get();
        Playback.Track t = Playback.current();
        long real = Frame.now();
        if (t == null || t.ad) {
            retireAll(real);
            titleKey = "";
            lastIndex = -2;
            return;
        }
        long now = now();
        UiFont font = UiFont.lyric(cfg.skyFont);

        if (!titleKey.equals(t.key)) {
            titleKey = t.key;
            lastIndex = -2;
            retireAll(real);
            if (cfg.skyTitleBanner && !t.title.isEmpty()) {
                spawn(m, t.title + (t.artist.isEmpty() ? "" : "  •  " + t.artist), now, now + 2800L, true, false, UiFont.lyric(cfg.skyFont));
            }
        }

        List<LyricLine> lines = Playback.lyrics();
        if (lines.isEmpty()) {
            if (cfg.skyNotes && t.playing && real > nextNote) {
                nextNote = real + 2200L + RN.nextInt(1600);
                spawn(m, RN.nextBoolean() ? "♪" : "♫", now, now + 1400L, false, true, UiFont.MINECRAFT);
            }
            return;
        }

        int i = Playback.lineAt(lines, now);
        if (i < 0 || i >= lines.size() || lines.get(i).getText() == null || lines.get(i).getText().trim().isEmpty()) {
            if (i != lastIndex) {
                lastIndex = i;
                lastKey = -1;
                retireAll(real);
            }
            if (cfg.skyNotes && t.playing && i >= 0 && real > nextNote) {
                long gap = (i + 1 < lines.size() ? lines.get(i + 1).getTimestampMs() : Long.MAX_VALUE) - now;
                if (gap > 2500L) {
                    nextNote = real + 2000L + RN.nextInt(1500);
                    spawn(m, RN.nextBoolean() ? "♪" : "♫", now, now + 1400L, false, true, UiFont.MINECRAFT);
                }
            }
            return;
        }

        long a = lines.get(i).getTimestampMs();
        long b = i + 1 < lines.size() ? lines.get(i + 1).getTimestampMs() : a + 4000L;
        List<String> parts = cut(lines.get(i).getText(), cfg.skyChunks);
        long span = Math.max(600L, Math.min(b - a, 7000L)) * 9L / 10L;
        int total = 0;
        for (String s : parts) total += s.length();
        int partIdx = 0, cum = 0;
        long partStart = a;
        for (int j = 0; j < parts.size(); j++) {
            long s0 = a + span * cum / Math.max(1, total);
            if (now >= s0) {
                partIdx = j;
                partStart = s0;
            }
            cum += parts.get(j).length();
        }
        int key = i * 64 + partIdx;
        if (i != lastIndex || key != lastKey) {
            boolean jumped = Math.abs(i - lastIndex) > 1 && lastIndex >= 0;
            lastIndex = i;
            lastKey = key;
            if (jumped) retireAll(real);
            int c2 = 0;
            for (int j = 0; j <= partIdx; j++) c2 += parts.get(j).length();
            long partEnd = partIdx + 1 < parts.size() ? a + span * c2 / Math.max(1, total) : b;
            spawn(m, parts.get(partIdx), partStart, partEnd, false, false, font);
        }
    }

    private static void retireAll(long real) {
        for (Ln l : air) if (l.dead == 0L) l.dead = real;
    }

    static List<String> cut(String text, boolean chunks) {
        List<String> result = new ArrayList<>();
        if (text == null) return result;
        text = text.replace('\t', ' ').replaceAll(" +", " ").trim();
        if (text.isEmpty()) return result;
        String[] words = text.split("\\s+");
        if (!chunks || words.length <= 5) {
            result.add(text);
            return result;
        }
        int numParts = (words.length + 3) / 4;
        int perPart = (words.length + numParts - 1) / numParts;
        StringBuilder sb = new StringBuilder();
        int count = 0;
        for (int i = 0; i < words.length; i++) {
            if (sb.length() > 0) sb.append(' ');
            sb.append(words[i]);
            count++;
            boolean punct = words[i].endsWith(",") || words[i].endsWith(";") || words[i].endsWith("-");
            boolean brk = punct && count >= 2 && words.length - i > 2;
            if (count >= perPart || brk || i == words.length - 1) {
                result.add(sb.toString());
                sb.setLength(0);
                count = 0;
            }
        }
        if (sb.length() > 0) result.add(sb.toString());
        return result;
    }

    private static void spawn(Measure m, String t, long st, long en, boolean title, boolean note, UiFont font) {
        spawnInto(air, m, t, st, en, title, note, font);
    }

    private static Ln spawnInto(List<Ln> list, Measure m, String t, long st, long en, boolean title, boolean note, UiFont font) {
        long r = Frame.now();
        if (!note) {
            for (Ln o : list) if (o.dead == 0L) o.dead = r;
        }
        Ln l = new Ln();
        l.text = t;
        l.font = font;
        int n = t.length();
        l.cs = new String[n];
        l.cw = new float[n];
        l.cx = new float[n];
        List<int[]> wl = new ArrayList<>();
        float x = 0;
        int s = -1;
        for (int i = 0; i < n; i++) {
            l.cs[i] = String.valueOf(t.charAt(i));
            l.cw[i] = m.width(l.cs[i], font);
            l.cx[i] = x;
            x += l.cw[i];
            boolean sp = t.charAt(i) == ' ';
            if (!sp && s < 0) s = i;
            if ((!sp && i != n - 1) || s < 0) continue;
            wl.add(new int[]{s, sp ? i : i + 1});
            s = -1;
        }
        l.w = x;
        for (int i = 0; i < n; i++) l.cx[i] -= x / 2;
        l.ws = new int[wl.size()];
        l.we = new int[wl.size()];
        l.wc = new float[wl.size()];
        for (int k = 0; k < wl.size(); k++) {
            int[] w = wl.get(k);
            l.ws[k] = w[0];
            l.we[k] = w[1];
            l.wc[k] = (l.cx[w[0]] + l.cx[w[1] - 1] + l.cw[w[1] - 1]) / 2;
        }
        l.st = st;
        l.en = Math.max(st + 600L, en);
        l.title = title;
        l.note = note;
        l.born = r;
        SkyPlacement pl = ModConfig.get().skyPlacement;
        if (note) {
            l.side = RN.nextBoolean() ? 1 : -1;
            l.dead = l.born + 1500L;
        } else if (ModConfig.get().splitActive() && list != preview) {
            l.side = sideCounter++ % 2 == 0 ? -1 : 1;
        } else if (pl == SkyPlacement.ALTERNATE) {
            l.side = sideCounter++ % 2 == 0 ? 1 : -1;
        } else if (pl == SkyPlacement.RIGHT) {
            l.side = 1;
        } else if (pl == SkyPlacement.LEFT) {
            l.side = -1;
        }
        list.add(l);
        while (list.size() > 24) list.remove(0);
        return l;
    }

    private static long wordStart(Ln l, int w) {
        long span = (long) (Math.min(l.en - l.st, 7000L) * 0.8);
        return l.st + span * l.ws[w] / Math.max(1, l.cs.length);
    }

    // ------------------------------------------------------------------ shared per-frame update

    private static long fadeOutMs() {
        SkyOutro o = ModConfig.get().skyOutro;
        return o == SkyOutro.FLOAT_UP ? 1600L : (o == SkyOutro.FADE ? 900L : 650L);
    }

    private static float update(Measure m) {
        tick(m);
        long real = Frame.now();
        float dt = lastFrame == 0 ? 0.016f : Math.min(0.1f, (real - lastFrame) / 1000.0f);
        lastFrame = real;
        long fade = fadeOutMs();
        air.removeIf(l -> l.dead > 0L && real - l.dead > (l.note ? 1500L : fade));

        // beat: a pulse on every new word (there is no audio level from Spotify), plus a soft sway
        Playback.Track t = Playback.current();
        long now = now();
        for (Ln l : air) {
            if (l.dead != 0 || l.note || l.title) continue;
            for (int w = 0; w < l.ws.length; w++) {
                long ws = wordStart(l, w);
                if (ws <= now && ws > lastBeatWord) {
                    lastBeatWord = ws;
                    beat = 1.0f;
                }
            }
        }
        beat = Math.max(0, beat - dt * 3.2f);
        return dt;
    }

    private static float level() {
        Playback.Track t = Playback.current();
        if (t == null || !t.playing) return 0;
        return Math.min(1, 0.35f + 0.15f * (float) Math.sin(Frame.now() / 150.0) + 0.6f * beat);
    }

    private static void stack(float dt, ModConfig cfg) {
        long real = Frame.now();
        long fade = fadeOutMs();
        int[] sideStack = new int[3];
        for (int j = air.size() - 1; j >= 0; j--) {
            Ln l = air.get(j);
            if (l.note) {
                l.up = easeOut(clamp((real - l.born) / 1500.0f)) * 0.6;
                continue;
            }
            int idx = l.side + 1;
            int n = sideStack[idx]++;
            double tgt = n * (l.title ? 0.35 : 0.42) * cfg.skyScale / 100.0;
            if (l.dead > 0L) {
                float k = easeOut(clamp((real - l.dead) / (float) fade));
                tgt += k * (cfg.skyOutro == SkyOutro.FLOAT_UP ? 1.1 : 0.35);
            }
            if (n >= cfg.skyStack && l.dead == 0) l.dead = real;
            l.up += (tgt - l.up) * (1.0 - Math.exp(-dt * 6.0f));
        }
    }

    // ------------------------------------------------------------------ 3D world

    public static void renderWorld(World3D w) {
        ModConfig cfg = ModConfig.get();
        if (!cfg.skyEnabled || cfg.skyMode == ModConfig.SkyMode.SCREEN) {
            if (!air.isEmpty() && !screenOnly) air.clear();
            return;
        }
        screenOnly = false;
        float dt = update(w::width);
        if (air.isEmpty()) return;
        Theme.update();

        double px = w.eyeX(), py = w.eyeY(), pz = w.eyeZ();
        float pyaw = w.yaw();
        for (Ln l : air) {
            if (!l.placed) aim(w, l, px, py, pz, pyaw, cfg);
        }
        if (cfg.skyFollow) {
            double fk = 1.0 - Math.exp(-dt * 6.5f);
            for (Ln l : air) {
                double[] tgt = target(l, px, py, pz, pyaw, cfg.skyDistance, cfg);
                l.x += (tgt[0] - l.x) * fk;
                l.y += (tgt[1] - l.y) * fk;
                l.z += (tgt[2] - l.z) * fk;
                float dy = (pyaw + yawOffset(l, cfg.skyDistance, cfg)) - l.yaw;
                dy = ((dy + 540) % 360) - 180;
                l.yaw += dy * (float) fk;
            }
        }
        stack(dt, cfg);

        float sz = cfg.skyScale / 100.0f * 0.025f;
        long real = Frame.now();
        Sink sink = new WorldSink(w, cfg.skySeeThrough);
        for (Ln l : air) {
            float[] f = fade(l, real, cfg);
            if (f[0] <= 0.02f) continue;
            w.push();
            w.translate(l.x - w.camX(), l.y + l.up * (cfg.skyFollow ? 1.0f : l.near) - w.camY(), l.z - w.camZ());
            if (cfg.skyBillboard) {
                w.rotateY(-w.camYaw());
                w.rotateX(w.camPitch());
            } else {
                w.rotateY(-l.yaw);
                if (l.pitch != 0) w.rotateX(l.pitch);
            }
            float s2 = (l.title ? sz * 0.75f : (l.note ? sz * 1.5f : sz)) * f[1] * (cfg.skyFollow ? 1.0f : l.near);
            w.scale(-s2, -s2, s2);
            drawLine(sink, l, f[0], cfg, now());
            w.pop();
        }
    }

    private static double[] target(Ln l, double px, double py, double pz, float pyaw, double ds, ModConfig cfg) {
        double rad = Math.toRadians(pyaw + yawOffset(l, ds, cfg));
        double lx = -Math.sin(rad), lz = Math.cos(rad);
        double y = py + cfg.skyHeight * 0.4;
        if (cfg.skyPlacement == SkyPlacement.SKY && !l.note) {
            y = py + ds * 0.75 + cfg.skyHeight;
        }
        return new double[]{px + lx * ds, y, pz + lz * ds};
    }

    /** Side lines keep their inner edge clear of the screen centre. */
    private static float yawOffset(Ln l, double ds, ModConfig cfg) {
        if (l.note) return l.side * 20.0f;
        SkyPlacement pl = cfg.skyPlacement;
        int side = cfg.splitActive() ? l.side
                : pl == SkyPlacement.LEFT ? -1 : (pl == SkyPlacement.RIGHT ? 1 : (pl == SkyPlacement.ALTERNATE ? l.side : 0));
        if (side == 0) return 0;
        float sz = cfg.skyScale / 100.0f * 0.025f * (l.title ? 0.75f : 1.0f);
        double halfW = l.w / 2.0 * sz * 1.15;
        float edge = (float) Math.toDegrees(Math.atan2(halfW, Math.max(1.0, ds)));
        return side * (cfg.skySideSpread + edge);
    }

    private static void aim(World3D w, Ln l, double px, double py, double pz, float pyaw, ModConfig cfg) {
        double ds = cfg.skyDistance;
        double[] tgt = target(l, px, py, pz, pyaw, ds, cfg);
        double hit = w.raycast(px, py, pz, tgt[0], py, tgt[2]);
        if (hit > 1.0) {
            ds = Math.max(0.8, hit - 0.35);
            tgt = target(l, px, py, pz, pyaw, ds, cfg);
        }
        l.near = (float) Math.max(0.25, Math.min(1.0, ds / cfg.skyDistance));
        if (l.near < 1.0f) tgt[1] = py + (tgt[1] - py) * l.near; // keep the height in proportion too
        l.x = tgt[0];
        l.y = tgt[1];
        l.z = tgt[2];
        l.yaw = pyaw + yawOffset(l, ds, cfg);
        l.pitch = cfg.skyPlacement == SkyPlacement.SKY && !l.note ? -32.0f : 0.0f;
        l.placed = true;
    }

    // ------------------------------------------------------------------ on screen

    /** Lyrics drawn flat on the HUD (on-screen mode). */
    public static void renderScreen(BaseGfx g, int sw, int sh) {
        ModConfig cfg = ModConfig.get();
        ModConfig.SkyMode mode = worldSupported ? cfg.skyMode : ModConfig.SkyMode.SCREEN;
        if (!cfg.skyEnabled || mode == ModConfig.SkyMode.WORLD) return;
        if (mode == ModConfig.SkyMode.SCREEN) {
            screenOnly = true;
            float dt = update(g::width);
            stack(dt, cfg);
        }
        if (air.isEmpty()) return;
        Theme.update();
        float base = cfg.skyScreenSize / 100.0f * 1.6f;
        float cy = sh * cfg.skyScreenY / 100.0f;
        long real = Frame.now();
        Sink sink = new ScreenSink(g);
        for (Ln l : air) {
            float[] f = fade(l, real, cfg);
            if (f[0] <= 0.02f) continue;
            float s = (l.title ? base * 0.75f : (l.note ? base * 1.4f : base)) * f[1];
            float x;
            if (cfg.splitActive() && !l.note) {
                // inner edge stays a clear gap away from the crosshair, the line grows outwards
                float half = l.w * s / 2.0f;
                x = sw / 2.0f + l.side * Math.min(sw / 2.0f - half - 8, sw * 0.07f + half);
            } else {
                x = sw / 2.0f + (l.note ? l.side * 60 : 0) + l.side * (l.note ? 0 : Math.min(sw * 0.22f, l.w * s * 0.6f));
            }
            float y = cy - (float) (l.up / (0.42 * cfg.skyScale / 100.0) * 13.0 * base);
            g.push();
            g.translate(x, y);
            g.scale(s, s);
            drawLine(sink, l, f[0], cfg, now());
            g.pop();
        }
    }

    // ------------------------------------------------------------------ settings preview

    private static final List<Ln> preview = new ArrayList<>();
    private static final String[] SAMPLE = {"City lights are humming softly", "Every window paints the night", "Neon skyline", "Carry me home"};
    private static long previewBase = -1, previewLast;
    private static int previewIdx;

    /** Sample lines cycling with the current settings, drawn flat at (cx, cy). */
    public static void renderPreview(BaseGfx g, float cx, float cy, float scale) {
        ModConfig cfg = ModConfig.get();
        long real = Frame.now();
        if (previewBase < 0 || real - previewLast > 1000L) {
            previewBase = real;
            previewIdx = 0;
            preview.clear();
        }
        previewLast = real;
        long now = real - previewBase;
        long slot = 3600L;
        int want = (int) (now / slot);
        if (preview.isEmpty() || want != previewIdx) {
            previewIdx = want;
            String text = SAMPLE[want % SAMPLE.length];
            spawnInto(preview, g::width, text, want * slot, want * slot + slot, false, false, UiFont.lyric(cfg.skyFont));
        }
        long fade = fadeOutMs();
        preview.removeIf(l -> l.dead > 0L && real - l.dead > fade);
        float dt = Math.min(0.1f, Frame.dt());
        int n = 0;
        for (int j = preview.size() - 1; j >= 0; j--) {
            Ln l = preview.get(j);
            double tgt = n++ * 13.0;
            if (l.dead > 0) {
                float k = easeOut(clamp((real - l.dead) / (float) fade));
                tgt += k * (cfg.skyOutro == SkyOutro.FLOAT_UP ? 30 : 10);
            }
            l.up += (tgt - l.up) * (1.0 - Math.exp(-dt * 6.0f));
        }
        Theme.update();
        Sink sink = new ScreenSink(g);
        float base = scale * cfg.skyScale / 100.0f;
        for (Ln l : preview) {
            float[] f = fade(l, real, cfg);
            if (f[0] <= 0.02f) continue;
            g.push();
            g.translate(cx, cy - (float) l.up * base);
            g.scale(base * f[1], base * f[1]);
            drawLine(sink, l, f[0], cfg, now);
            g.pop();
        }
    }

    // ------------------------------------------------------------------ drawing one line

    /** {alpha, zoom} of a line from its age and outro. */
    private static float[] fade(Ln l, long real, ModConfig cfg) {
        if (l.dead == 0) return new float[]{1, 1};
        float q = clamp((real - l.dead) / (float) (l.note ? 1500L : fadeOutMs()));
        float e = easeOut(q);
        SkyOutro o = cfg.skyOutro;
        boolean zoom = !l.note && (o == SkyOutro.ZOOM_IN || o == SkyOutro.ZOOM_OUT);
        float fa = zoom ? 1 - e : 1 - q * q;
        float zm = zoom ? (o == SkyOutro.ZOOM_IN ? 1 + 0.6f * e : 1 - 0.5f * e) : 1;
        return new float[]{fa, zm};
    }

    interface Sink {
        void push();

        void pop();

        void translate(float x, float y);

        void scale(float s);

        void rotate(float rad);

        void text(String s, float x, float y, int argb, UiFont f, float depth);

        /** Soft glow centred on (cx, cy) with half sizes hw x hh. */
        void glow(float cx, float cy, float hw, float hh, int argb);

        void streak(float x0, float y, float len, float hh, int dir, int argb);

        void spark(float cx, float cy, float r, int argb);
    }

    static void drawLine(Sink k, Ln l, float fa, ModConfig cfg, long now) {
        long real = Frame.now();
        if (cfg.skyBounce && !l.note && !l.title && l.dead == 0) {
            float bounce = 1 + 0.08f * level();
            k.scale(bounce);
        }
        ModConfig.SkyIntro an = l.title ? ModConfig.SkyIntro.FADE : cfg.skyIntro;
        float sh = l.dead > 0 && cfg.skyOutro == SkyOutro.SHATTER && !l.note ? easeOut(clamp((real - l.dead) / 650.0f)) : 0;
        boolean hl = cfg.skyHighlight;
        int sung = sungColor(cfg);
        int glowC = Col.lighten(glowColor(cfg), 0.25f);
        float glowStrength = cfg.skyGlowStrength / 100.0f;
        float glowSize = cfg.skyGlowSize / 100.0f;
        float pulse = 0.75f + 0.5f * level();
        float la = easeOut(clamp((now - l.st) / 350.0f));

        // per word progress
        int nw = l.ws.length;
        float[] wp = new float[nw];
        for (int w = 0; w < nw; w++) {
            long t0 = wordStart(l, w);
            wp[w] = l.note ? clamp((real - l.born) / 320.0f) : (l.dead > 0 ? 1 : clamp((now - t0) / (an == ModConfig.SkyIntro.POP ? 380.0f : 480.0f)));
        }

        // 1. glow, sparks and rays behind the text
        if (cfg.skyGlow && glowStrength > 0.01f) {
            float halo = Math.min(l.w / 2 + 12 * glowSize, 160);
            k.glow(0, 0.5f, halo, 7 * glowSize + 3, Col.a(glowC, Math.min(1, glowStrength * pulse * 0.42f * fa)));
            for (int w = 0; w < nw; w++) {
                float wa = an == ModConfig.SkyIntro.FADE ? la : easeOut(wp[w]);
                if (wa <= 0.3f) continue;
                float ww = l.cx[l.we[w] - 1] + l.cw[l.we[w] - 1] - l.cx[l.ws[w]];
                int c = cfg.skyColorMode == ModConfig.SkyColorMode.RAINBOW ? rainbow(w) : glowC;
                k.glow(l.wc[w], 0.5f, Math.min(ww / 2 + 4 * glowSize, 50), 4.5f * glowSize + 1.5f, Col.a(c, Math.min(1, glowStrength * pulse * 0.7f * (wa - 0.3f) * fa)));
                if (cfg.skyRays) {
                    float len = Math.min(ww * 0.7f + 6, 28);
                    int rc = Col.a(c, glowStrength * fa * 0.3f * wa);
                    k.streak(l.wc[w] - ww / 2, 0.5f, len, 3 * glowSize, -1, rc);
                    k.streak(l.wc[w] + ww / 2, 0.5f, len, 3 * glowSize, 1, rc);
                }
            }
        }
        if (cfg.skySparks && !l.note) {
            for (int s = 0; s < 5; s++) {
                float hx = hash(l.born * 13L + s * 17L);
                float hy = hash(l.born * 29L + s * 7L);
                float px = (hx - 0.5f) * l.w * 0.9f;
                float py = (float) Math.sin(real / 300.0 + s * 1.7) * 5 - 6 + hy * 10;
                float tw = 0.5f + 0.5f * (float) Math.sin(real / 180.0 + s * 2.3);
                k.spark(px, py, (1.2f + 1.2f * tw) * glowSize, Col.a(glowC, 0.6f * fa * pulse * tw));
            }
        }

        // 2. the characters
        for (int w = 0; w < nw; w++) {
            long t0 = wordStart(l, w);
            float p = wp[w];
            float we = easeOut(p);
            float wordAlpha = we, s = 1, yo = 0, blur = 0;
            switch (an) {
                case RISE:
                    s = 0.9f + 0.1f * we;
                    yo = (1 - we) * (1 - we) * 16;
                    break;
                case POP: {
                    float c = 2.4f, q = p - 1;
                    s = 0.35f + 0.65f * (1 + (c + 1) * q * q * q + c * q * q);
                    wordAlpha = clamp(p * 3);
                    break;
                }
                case TYPEWRITER:
                    wordAlpha = p > 0 ? 1 : 0;
                    break;
                case FADE:
                    wordAlpha = la;
                    break;
                case WAVE:
                    yo = (float) Math.sin(real / 260.0 + w * 0.9) * 4;
                    wordAlpha = clamp(p * 2);
                    break;
                case DROP:
                    yo = -(1 - we) * (1 - we) * 20;
                    s = 0.85f + 0.15f * we;
                    break;
                case BLUR:
                    s = 1.25f - 0.25f * we;
                    blur = 1 - we;
                    wordAlpha = clamp(p * 1.6f);
                    break;
                default: // cinematic
                    s = 0.92f + 0.08f * we;
                    yo = (1 - we) * (1 - we) * 10;
                    wordAlpha = clamp(p * 2.2f);
                    break;
            }
            int baseCol = cfg.skyColorMode == ModConfig.SkyColorMode.RAINBOW ? Col.mixRgb(rainbow(w) | 0xFF000000, 0xFFFFFFFF, 0.55f) & 0xFFFFFF : cfg.skyTextColor;
            int col = baseCol;
            if (hl && !l.note && !l.title) {
                if (an == ModConfig.SkyIntro.FADE && p < 0.75f) {
                    col = Col.mixRgb(baseCol | 0xFF000000, 0xFF000000, 0.45f) & 0xFFFFFF;
                } else if (l.dead == 0L) {
                    int sc = cfg.skyColorMode == ModConfig.SkyColorMode.RAINBOW ? rainbow(w) : sung;
                    col = Col.mixRgb(sc | 0xFF000000, baseCol | 0xFF000000, clamp((now - t0 - 300L) / 900.0f)) & 0xFFFFFF;
                }
            }
            long wen = w + 1 < nw ? wordStart(l, w + 1) : Math.max(wordStart(l, w) + 300L, l.st + (long) (Math.min(l.en - l.st, 7000L) * 0.85));
            for (int ci = l.ws[w]; ci < l.we[w]; ci++) {
                float ca = wordAlpha, cs = s, cy = yo, ox = 0, rot = 0;
                int cc = col;
                if (an == ModConfig.SkyIntro.CINEMATIC && !l.note && !l.title) {
                    int len = l.we[w] - l.ws[w];
                    int idx = ci - l.ws[w];
                    long tc = t0 + (wen - t0) * idx / Math.max(1, len);
                    float cp = clamp((now - tc) / 220.0f);
                    float ce = easeOut(cp);
                    cs = s * (0.85f + 0.15f * ce);
                    cy = yo + (1 - ce) * (1 - ce) * 6;
                    ca = l.dead > 0 ? 1 : clamp(cp * 2.5f);
                    if (hl && l.dead == 0L) {
                        if (now < tc) {
                            cc = Col.mixRgb(baseCol | 0xFF000000, 0xFF000000, 0.3f) & 0xFFFFFF;
                        } else {
                            float fl = clamp((now - tc) / 160.0f);
                            float fd = clamp((now - tc - 220L) / 1000.0f);
                            int sc = cfg.skyColorMode == ModConfig.SkyColorMode.RAINBOW ? rainbow(w) : sung;
                            cc = Col.mixRgb(Col.mixRgb(0xFFFFFFFF, sc | 0xFF000000, fl), baseCol | 0xFF000000, fd) & 0xFFFFFF;
                        }
                    }
                }
                if (sh > 0) {
                    float h1 = hash(l.born * 31L + ci), h2 = hash(l.born * 17L + ci * 7L), h3 = hash(l.born * 7L + ci * 13L);
                    ox = (h1 - 0.5f) * 90 * sh + (l.cx[ci] - l.wc[w]) * 0.6f * sh;
                    cy += -(0.4f + h2) * 46 * sh + 70 * sh * sh;
                    rot += (h3 - 0.5f) * 4 * sh;
                    cs *= 1 - 0.35f * sh;
                    ca *= 1 - sh;
                }
                float fin = ca * fa;
                if (fin < 0.02f) continue;
                k.push();
                k.translate(l.cx[ci] + l.cw[ci] / 2 + ox, cy);
                if (rot != 0) k.rotate(rot);
                k.scale(cs);
                float gx = -l.cw[ci] / 2;
                if (blur > 0.02f) {
                    // focus-in: ghost copies around the glyph that converge
                    float d = blur * 2.2f;
                    int ghost = Col.a(cc, fin * 0.22f * blur);
                    k.text(l.cs[ci], gx - d, -4, ghost, l.font, 0.05f);
                    k.text(l.cs[ci], gx + d, -4, ghost, l.font, 0.05f);
                }
                if (cfg.skyShadow) {
                    k.text(l.cs[ci], gx + 0.9f, -3.1f, Col.a(cfg.skyShadowColor, fin * 0.85f), l.font, 0.0f);
                }
                k.text(l.cs[ci], gx, -4, Col.a(cc, fin), l.font, -0.12f);
                k.pop();
            }
        }
    }

    private static int sungColor(ModConfig cfg) {
        switch (cfg.skyColorMode) {
            case CUSTOM: return cfg.skySungColor;
            case COVER: return AlbumPalette.active() ? AlbumPalette.vivid() : Theme.accent();
            default: return Theme.accent();
        }
    }

    private static int glowColor(ModConfig cfg) {
        switch (cfg.skyColorMode) {
            case CUSTOM: return cfg.skyGlowColor;
            case COVER: return AlbumPalette.active() ? AlbumPalette.second() : Theme.accent2();
            default: return Theme.accent();
        }
    }

    private static int rainbow(int w) {
        return Col.hsv((Frame.now() % 6000L) / 6000.0f + w * 0.09f, 0.65f, 1.0f);
    }

    private static float hash(long a) {
        a = a * 6364136223846793005L + 1442695040888963407L;
        a ^= a >>> 29;
        return (float) (a >>> 11 & 0xFFFFL) / 65535.0f;
    }

    private static float easeOut(float p) {
        float q = 1 - p;
        return 1 - q * q * q * q;
    }

    private static float clamp(float v) {
        return v < 0 ? 0 : (v > 1 ? 1 : v);
    }

    // ------------------------------------------------------------------ sinks

    private static final class WorldSink implements Sink {
        private final World3D w;
        private final boolean see;

        WorldSink(World3D w, boolean see) {
            this.w = w;
            this.see = see;
        }

        public void push() { w.push(); }

        public void pop() { w.pop(); }

        public void translate(float x, float y) { w.translate(x, y, 0); }

        public void scale(float s) { w.scale(s, s, 1); }

        public void rotate(float rad) { w.rotateZ((float) Math.toDegrees(rad)); }

        public void text(String s, float x, float y, int argb, UiFont f, float depth) {
            if (depth != 0) {
                w.push();
                w.translate(0, 0, depth);
                w.text(s, x, y, argb, f, see);
                w.pop();
            } else {
                w.text(s, x, y, argb, f, see);
            }
        }

        public void glow(float cx, float cy, float hw, float hh, int argb) {
            int a = Col.alpha(argb);
            if (a < 3) return;
            int rgb = argb & 0xFFFFFF;
            int c0 = argb, c1 = Col.a(rgb, a / 255.0f * 0.42f), c2 = rgb;
            int n = 22;
            w.push();
            w.translate(0, 0, 0.3f);
            for (int i = 0; i < n; i++) {
                double a0 = Math.PI * 2 * i / n, a1 = Math.PI * 2 * (i + 1) / n;
                float x0 = (float) Math.cos(a0), y0 = (float) Math.sin(a0), x1 = (float) Math.cos(a1), y1 = (float) Math.sin(a1);
                float r = 0.45f;
                w.quad(cx, cy, c0, cx, cy, c0, cx + x1 * hw * r, cy + y1 * hh * r, c1, cx + x0 * hw * r, cy + y0 * hh * r, c1);
                w.quad(cx + x0 * hw * r, cy + y0 * hh * r, c1, cx + x1 * hw * r, cy + y1 * hh * r, c1, cx + x1 * hw, cy + y1 * hh, c2, cx + x0 * hw, cy + y0 * hh, c2);
            }
            w.pop();
        }

        public void streak(float x0, float y, float len, float hh, int dir, int argb) {
            if (Col.alpha(argb) < 3) return;
            int z = argb & 0xFFFFFF;
            float x1 = x0 + len * dir;
            w.push();
            w.translate(0, 0, 0.25f);
            w.quad(x0, y - hh, z, x0, y, argb, x1, y, z, x1, y - hh, z);
            w.quad(x0, y, argb, x0, y + hh, z, x1, y + hh, z, x1, y, z);
            w.pop();
        }

        public void spark(float cx, float cy, float r, int argb) {
            if (Col.alpha(argb) < 3) return;
            int z = argb & 0xFFFFFF;
            float t = r * 0.2f;
            w.push();
            w.translate(0, 0, 0.2f);
            w.quad(cx, cy - r * 1.6f, z, cx + t, cy, argb, cx, cy + r * 1.6f, z, cx - t, cy, argb);
            w.quad(cx - r * 1.6f, cy, z, cx, cy - t, argb, cx + r * 1.6f, cy, z, cx, cy + t, argb);
            w.pop();
            glow(cx, cy, r * 1.4f, r * 1.4f, Col.fade(argb, 0.5f));
        }
    }

    private static final class ScreenSink implements Sink {
        private final BaseGfx g;

        ScreenSink(BaseGfx g) {
            this.g = g;
        }

        public void push() { g.push(); }

        public void pop() { g.pop(); }

        public void translate(float x, float y) { g.translate(x, y); }

        public void scale(float s) { g.scale(s, s); }

        public void rotate(float rad) { g.rotate(rad); }

        public void text(String s, float x, float y, int argb, UiFont f, float depth) {
            if (Col.alpha(argb) < 8) return;
            g.text(s, x, y, argb, f, false);
        }

        public void glow(float cx, float cy, float hw, float hh, int argb) {
            Draw.glow(g, cx, cy, hw, hh, argb);
        }

        public void streak(float x0, float y, float len, float hh, int dir, int argb) {
            Draw.fadeH(g, dir > 0 ? x0 : x0 - len, y - hh * 0.25f, len, hh * 0.5f, argb, dir < 0);
        }

        public void spark(float cx, float cy, float r, int argb) {
            Draw.glow(g, cx, cy, r * 1.6f, r * 1.6f, argb);
            Draw.circle(g, cx, cy, r * 0.35f, argb);
        }
    }
}
