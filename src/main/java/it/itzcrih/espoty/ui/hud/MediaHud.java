package it.itzcrih.espoty.ui.hud;

import it.itzcrih.espoty.config.ModConfig;
import it.itzcrih.espoty.config.ModConfig.HudStyle;
import it.itzcrih.espoty.core.Playback;
import it.itzcrih.espoty.lyrics.LyricLine;
import it.itzcrih.espoty.ui.anim.Anim;
import it.itzcrih.espoty.ui.anim.Ease;
import it.itzcrih.espoty.ui.anim.Frame;
import it.itzcrih.espoty.ui.art.AlbumArt;
import it.itzcrih.espoty.ui.gfx.BaseGfx;
import it.itzcrih.espoty.ui.gfx.Col;
import it.itzcrih.espoty.ui.gfx.Draw;
import it.itzcrih.espoty.ui.gfx.Tex;
import it.itzcrih.espoty.ui.gfx.UiFont;
import it.itzcrih.espoty.ui.theme.Theme;
import it.itzcrih.espoty.ui.widget.Sounds;

import java.util.List;

/**
 * The in-game now-playing HUD, in four styles (Card, Compact, Island, Large) after BetterClient's media
 * player: long titles scroll pixel by pixel behind a clip, the progress moves every frame, and every
 * change (track, play / pause, controls, hover, appearing) is eased instead of jumping.
 */
public final class MediaHud {

    /** One instance per place it is drawn (in-game HUD, editor / settings preview, title screen). */
    public static final MediaHud GAME = new MediaHud();
    public static final MediaHud PREVIEW = new MediaHud();
    public static final MediaHud MENU = new MediaHud();

    // ------------------------------------------------------------------ state

    private static final class Shown {
        String key = "", title = "", artist = "";
        AlbumArt.Art art;
        String artUrl = "";
    }

    private Shown cur = new Shown(), prev;
    private long changeAt, appearAt, lastFrame, pausedSince = -1;
    private final Anim vis = new Anim(0, 11f), playA = new Anim(0, 9f), ctrlA = new Anim(0, 12f), timeA = new Anim(0, 10f);
    private final Anim lyricVis = new Anim(0, 10f);
    private final Anim[] hover = {new Anim(0, 16f), new Anim(0, 16f), new Anim(0, 16f), new Anim(0, 16f)};
    private final Anim seekHover = new Anim(0, 14f);
    private float progAnim = -1f, spin;
    private String lyricCur = "", lyricPrev = "";
    private long lyricAt;

    // last frame's layout, in absolute GUI coordinates (for clicks and the editor)
    public float lastX, lastY, lastW, lastH;
    private final float[][] ctrlRects = new float[4][];
    private float[] seekRect;
    private boolean drewControls;

    // per-frame context
    private BaseGfx g;
    private ModConfig cfg;
    private Playback.Track t;
    private float W, H, A, C;
    private int accent, bgRgb = -1;
    private float bgA;
    private long now, shownPos, since;
    private float change;
    private boolean playing, interactive;
    private float mx, my;
    private UiFont fRegular, fBold;

    // ------------------------------------------------------------------ public API

    /** The title screen always uses a horizontal card: the tall Large style would cover the menu buttons. */
    private HudStyle style(ModConfig c) {
        return this == MENU && c.hudStyle == HudStyle.LARGE ? HudStyle.CARD : c.hudStyle;
    }

    /** Size of the HUD (unscaled) for the current settings, including the lyric line. */
    public float[] size(ModConfig c) {
        float wf = c.hudWidth / 100.0f;
        float w, h;
        switch (style(c)) {
            case COMPACT: w = 186 * wf; h = 24; break;
            case ISLAND: w = 182 * wf; h = 32; break;
            case LARGE: w = 128 * wf; h = largeHeight(c, w); break;
            default: w = 214 * wf; h = 54; break;
        }
        return new float[]{w, h};
    }

    /**
     * Draws the HUD at its configured place.
     * @param interactive a screen (chat) is open: controls are shown and can be clicked
     * @param preview draws even with nothing playing (editor / settings preview)
     */
    public void renderAnchored(BaseGfx g, int screenW, int screenH, float mouseX, float mouseY, boolean interactive, boolean preview) {
        ModConfig c = ModConfig.get();
        float[] sz = size(c);
        float s = c.hudScale / 100.0f;
        float lyricExtra = c.hudLyrics ? 20 : 0;
        float w = sz[0] * s, h = sz[1] * s;
        float[] pos = position(c, screenW, screenH, w, h + lyricExtra * s);
        boolean lyricAbove = c.hudAnchor.ay == 2;
        float y = pos[1] + (lyricAbove ? lyricExtra * s : 0);
        render(g, pos[0], y, s, mouseX, mouseY, interactive, preview);
    }

    /** Top-left corner of the HUD box of size w x h for the configured anchor and offsets. */
    public static float[] position(ModConfig c, int sw, int sh, float w, float h) {
        float x, y;
        switch (c.hudAnchor.ax) {
            case 0: x = c.hudOffsetX; break;
            case 1: x = (sw - w) / 2 + c.hudOffsetX; break;
            default: x = sw - w - c.hudOffsetX; break;
        }
        switch (c.hudAnchor.ay) {
            case 0: y = c.hudOffsetY; break;
            case 1: y = (sh - h) / 2 + c.hudOffsetY; break;
            default: y = sh - h - c.hudOffsetY; break;
        }
        x = Math.max(0, Math.min(sw - w, x));
        y = Math.max(0, Math.min(sh - h, y));
        return new float[]{x, y};
    }

    public void render(BaseGfx g, float x, float y, float scale, float mouseX, float mouseY, boolean interactive, boolean preview) {
        this.g = g;
        this.cfg = ModConfig.get();
        Theme.update();
        now = Frame.now();
        if (now - lastFrame > 1500L) {
            vis.snap(0);
            progAnim = -1;
        }
        lastFrame = now;
        drewControls = false;

        if (preview) Playback.previewDemo();
        Playback.Track in = Playback.current();
        if (in != null && in.ad) in = null;
        boolean have = in != null;
        if (!have && (preview || cfg.hudShowIdle)) {
            in = new Playback.Track();
            in.title = "Nothing playing";
            in.artist = Playback.spotifyRunning() ? "Play a song on Spotify" : "Open Spotify to start";
            in.key = "\u0000idle";
        }

        // auto hide while paused
        boolean hidden = false;
        if (have && cfg.hudAutoHide && !preview) {
            if (!in.playing) {
                if (pausedSince < 0) pausedSince = now;
                hidden = now - pausedSince > cfg.hudAutoHideSeconds * 1000L && !interactive;
            } else {
                pausedSince = -1;
            }
        }

        if (in != null && !hidden) {
            if (!in.key.equals(cur.key)) {
                prev = vis.get() > 0.05f && !cur.key.isEmpty() ? cur : null;
                Shown n = new Shown();
                n.key = in.key;
                changeAt = now;
                cur = n;
            }
            if (vis.get() < 0.02f) appearAt = now;
            cur.title = in.title;
            cur.artist = in.artist;
            cur.artUrl = in.artUrl;
            if (have) {
                AlbumArt.Art a = Playback.art();
                if (a != null) cur.art = a;
            }
            t = in;
        } else if (vis.get() < 0.02f || cur.key.isEmpty()) {
            vis.snap(0);
            lastW = 0;
            return;
        }
        float v = vis.to(in != null && !hidden ? 1 : 0);
        if (t == null) return;
        playing = t.playing && in != null && have;
        float pl = playA.to(playing);
        change = cfg.animations ? Ease.outCubic((now - changeAt) / 250.0f) : 1.0f;
        if (change >= 1.0f) prev = null;

        shownPos = have ? Playback.position() : 0;
        float target = have && t.durationMs > 0 ? Col.clamp01(shownPos / (float) t.durationMs) : 0;
        if (progAnim < 0 || !cfg.animations || Math.abs(target - progAnim) < 0.004f || Math.abs(target - progAnim) > 0.3f) progAnim = target;
        else progAnim += (target - progAnim) * (1 - (float) Math.exp(-12 * Frame.dt()));
        timeA.to(have && t.durationMs > 0);
        if (playing) spin = (spin + Frame.dt() * 40.0f) % 360.0f;

        this.interactive = interactive && have && (cfg.hudChatControls || this == MENU);
        ctrlA.to(this.interactive);

        accent = Theme.accent();
        bgRgb = cfg.hudBgColor & 0xFFFFFF;
        bgA = cfg.hudBgOpacity / 100.0f;
        since = now - Math.max(changeAt, appearAt);

        // lyric line
        String lyric = "";
        float lyricK = 0;
        if (cfg.hudLyrics && have) {
            List<LyricLine> lines = Playback.lyrics();
            int i = Playback.lineAt(lines, shownPos + 150);
            if (i >= 0) {
                String s = lines.get(i).getText();
                if (s != null && !s.trim().isEmpty()) {
                    lyric = s.trim();
                    long st = lines.get(i).getTimestampMs();
                    long en = i + 1 < lines.size() ? lines.get(i + 1).getTimestampMs() : st + 4000L;
                    lyricK = Col.clamp01((shownPos - st) / (float) Math.max(500L, en - st));
                }
            }
        } else if (cfg.hudLyrics && preview) {
            lyric = "Lyrics of the song appear here";
            lyricK = (now % 4000L) / 4000.0f;
        }
        if (!lyric.equals(lyricCur)) {
            lyricPrev = lyricCur;
            lyricCur = lyric;
            lyricAt = now;
        }
        float lv = lyricVis.to(!lyric.isEmpty());

        // layout
        float[] sz = size(cfg);
        W = sz[0];
        H = sz[1];
        fRegular = UiFont.of(cfg.hudFont, false);
        fBold = cfg.hudBoldTitle ? UiFont.of(cfg.hudFont, true) : fRegular;

        A = v;
        C = A * (cfg.hudPauseDim && have ? 1.0f - 0.3f * (1.0f - pl) : 1.0f);

        g.push();
        g.translate(x, y + (1 - v) * -6 * scale);
        g.scale(scale, scale);
        lastX = g.absX(0);
        lastY = g.absY(0);
        lastW = W * scale;
        lastH = H * scale;
        mx = g.localX(mouseX);
        my = g.localY(mouseY);

        float r = style(cfg) == HudStyle.ISLAND ? H * 0.5f : Math.min(cfg.hudCorner, H * 0.5f);

        boolean lyricAbove = cfg.hudAnchor.ay == 2;
        if (lv > 0.02f) drawLyric(r, lyricK, lyricAbove);

        // card
        if (bgA > 0.01f) {
            if (cfg.hudShadow) Draw.shadow(g, 0, 0, W, H, 8, 0.45f * A * Math.min(1, bgA * 1.6f));
            Draw.round(g, 0, 0, W, H, r, Col.a(bgRgb, bgA * A));
            if (cfg.hudCoverTint) {
                Draw.roundH(g, 0, 0, W, H, r, Col.a(accent, 0.22f * A * Math.min(1, bgA * 1.5f)), Col.a(accent, 0.02f * A));
            }
        }
        if (cfg.hudBorder) {
            Draw.outline(g, 0, 0, W, H, r, 1.0f, Col.a(cfg.hudBorderColor, 0.5f * A));
        } else if (bgA > 0.01f) {
            Draw.outline(g, 0, 0, W, H, r, 0.6f, Col.a(0xFFFFFF, 0.07f * A));
        }
        if (cfg.hudAccentBar && style(cfg) != HudStyle.ISLAND) {
            float m = Math.max(6, r);
            Draw.round(g, 2.5f, m, 2, H - 2 * m, 1, Col.a(accent, A));
        }

        switch (style(cfg)) {
            case COMPACT: drawCompact(); break;
            case ISLAND: drawIsland(); break;
            case LARGE: drawLarge(); break;
            default: drawCard(); break;
        }
        g.pop();
        if (!drewControls) {
            for (int i = 0; i < ctrlRects.length; i++) ctrlRects[i] = null;
        }
        if (!this.interactive) seekRect = null;
    }

    /** Handles a click while chat is open. Returns true when the HUD used it. */
    public boolean click(double x, double y) {
        if (!interactive || vis.get() < 0.5f) return false;
        for (int i = 0; i < ctrlRects.length; i++) {
            float[] r = ctrlRects[i];
            if (r != null && x >= r[0] && x < r[2] && y >= r[1] && y < r[3]) {
                Sounds.click();
                switch (i) {
                    case 0: Playback.previous(); break;
                    case 1: Playback.togglePlay(); break;
                    case 2: Playback.next(); break;
                    default: Playback.toggleLike(); break;
                }
                return true;
            }
        }
        if (seekRect != null && t != null && t.canSeek && t.durationMs > 0
                && x >= seekRect[0] && x < seekRect[2] && y >= seekRect[1] && y < seekRect[3]) {
            float p = (float) ((x - seekRect[0]) / (seekRect[2] - seekRect[0]));
            Playback.seek((long) (p * t.durationMs));
            progAnim = p;
            Sounds.click();
            return true;
        }
        return x >= lastX && x < lastX + lastW && y >= lastY && y < lastY + lastH;
    }

    // ------------------------------------------------------------------ styles

    private void drawCard() {
        float pad = 7;
        float cs = H - 2 * pad;
        float tx = pad + (cfg.hudAccentBar ? 3 : 0);
        if (cfg.hudShowCover) {
            cover(tx, pad, cs, Math.min(5.5f, cfg.hudCorner), false);
            tx += cs + 8;
        } else {
            tx += 2;
        }
        float ca = ctrlA.get();
        boolean eq = cfg.hudEqualizer;
        float reserve = Math.max(ca > 0.02f ? (cfg.hudLikeButton ? 64 : 50) : 0, eq && ca < 0.98f ? 18 : 0) + pad;
        float maxW = W - tx - reserve;
        boolean both = cfg.hudShowTitle && cfg.hudShowArtist;
        float shift = cfg.hudShowProgress ? 0 : 6;
        if (cfg.hudShowTitle || !cfg.hudShowArtist) title(tx, (both ? 9 : 14.5f) + shift, maxW, 1.0f, 0);
        if (cfg.hudShowArtist) artist(tx, (both ? 20.5f : 14.5f) + shift, maxW, 0.85f, 0);

        if (eq && ca < 0.98f) equalizer(W - pad - 13, 20 + shift, 10, 1 - ca);
        if (ca > 0.02f) {
            float cx = W - pad - 5.5f - 30 - (cfg.hudLikeButton ? 14 : 0);
            controls(cx, 13.5f + shift, 11, 15, ca);
        }

        if (cfg.hudShowProgress) {
            float rowY = H - pad - 8.5f;
            float bx = tx, bw = W - pad - tx;
            float ta = timeA.get();
            if (cfg.hudShowTime && ta > 0.02f) {
                String l = Playback.time(shownPos), rr = rightTime();
                float lw = Draw.width(g, l, 0.72f, fRegular), rw = Draw.width(g, rr, 0.72f, fRegular);
                Draw.text(g, l, tx, rowY + 1, 0.72f, Col.a(cfg.hudTimeColor, C * ta), fRegular, cfg.hudTextShadow);
                Draw.text(g, rr, W - pad - rw, rowY + 1, 0.72f, Col.a(cfg.hudTimeColor, C * ta), fRegular, cfg.hudTextShadow);
                bx = tx + (lw + 5) * ta;
                bw = W - pad - (rw + 5) * ta - bx;
            }
            progress(bx, rowY + 3.5f, bw);
        }
    }

    private void drawCompact() {
        float tx = 5 + (cfg.hudAccentBar ? 3 : 0);
        if (cfg.hudShowCover) {
            float cs = H - 8;
            cover(tx - 1, 4, cs, 3.5f, false);
            tx += cs + 5;
        } else {
            tx += 3;
        }
        float ca = ctrlA.get();
        float ta = timeA.get();
        String tm = cfg.hudShowTime && ta > 0.02f ? Playback.time(shownPos) + " / " + rightTime() : null;
        float tmW = tm == null ? 0 : Draw.width(g, tm, 0.7f, fRegular) + 6;
        float eqW = cfg.hudEqualizer ? 16 : 0;
        float reserve = Math.max(ca > 0.02f ? 41 : 0, ca < 0.98f ? tmW * ta + eqW : 0) + 6;
        float maxW = W - tx - reserve;
        float ty = (H - 8) * 0.5f - (cfg.hudShowProgress ? 0.5f : 0);
        oneLine(tx, ty, maxW, 0.95f);
        float rx = W - 6;
        if (cfg.hudEqualizer && ca < 0.98f) {
            equalizer(rx - 12, ty + 8.5f, 8, 1 - ca);
            rx -= 16;
        }
        if (tm != null && ca < 0.98f) {
            Draw.text(g, tm, rx - tmW + 6, ty + 1.5f, 0.7f, Col.a(cfg.hudTimeColor, C * (1 - ca) * ta), fRegular, cfg.hudTextShadow);
        }
        if (ca > 0.02f) controls(W - 6 - 4.5f - 24, H * 0.5f - (cfg.hudShowProgress ? 0.5f : 0), 9, 12, ca);
        if (cfg.hudShowProgress) {
            float inset = Math.max(4, Math.min(cfg.hudCorner, H * 0.5f) * 0.75f);
            progressLine(inset, H - 2.6f, W - inset * 2, 1.6f);
            if (interactive) seekRect = new float[]{g.absX(inset), g.absY(H - 5), g.absX(W - inset), g.absY(H)};
        }
    }

    private void drawIsland() {
        float mid = H * 0.5f;
        float tx = 13;
        if (cfg.hudShowCover) {
            float rad = mid - 4.5f;
            if (cfg.hudShowProgress) {
                Draw.arc(g, mid, mid, rad + 2.2f, 1.4f, 0, 1, Col.a(0xFFFFFF, 0.13f * A));
                Draw.arc(g, mid, mid, rad + 2.2f, 1.4f, 0, progAnim, Col.a(accent, C));
            }
            cover(mid - rad, mid - rad, rad * 2, rad, cfg.hudSpinCover);
            Draw.circle(g, mid, mid, 1.6f, Col.a(bgA > 0.01f ? bgRgb : 0x101216, 0.9f * A));
            tx = H + 3;
        }
        float ca = ctrlA.get();
        float ta = timeA.get();
        String tm = cfg.hudShowTime && ta > 0.02f ? (cfg.hudShowRemaining ? rightTime() : Playback.time(shownPos)) : null;
        float tmW = tm == null ? 0 : Draw.width(g, tm, 0.7f, fRegular) + 5;
        float eqW = cfg.hudEqualizer ? 15 : 0;
        float reserve = Math.max(ca > 0.02f ? 40 : 0, ca < 0.98f ? tmW * ta + eqW : 0) + 11;
        float maxW = W - tx - reserve;
        boolean both = cfg.hudShowTitle && cfg.hudShowArtist;
        if (cfg.hudShowTitle || !cfg.hudShowArtist) title(tx, both ? mid - 9.5f : mid - 4, maxW, 0.95f, 0);
        if (cfg.hudShowArtist) artist(tx, both ? mid + 1.5f : mid - 3.5f, maxW, 0.78f, 0);
        float rx = W - 11;
        if (cfg.hudEqualizer && ca < 0.98f) {
            equalizer(rx - 11, mid + 5, 10, 1 - ca);
            rx -= 15;
        }
        if (tm != null && ca < 0.98f) Draw.text(g, tm, rx - tmW + 5, mid - 2.5f, 0.7f, Col.a(cfg.hudTimeColor, C * (1 - ca) * ta), fRegular, cfg.hudTextShadow);
        if (ca > 0.02f) controls(W - 11 - 4.5f - 24, mid, 9, 12, ca);
        if (cfg.hudShowProgress && !cfg.hudShowCover) progressLine(mid, H - 3, W - H, 1.6f);
    }

    private static float largeHeight(ModConfig c, float w) {
        float h = 8;
        if (c.hudShowCover) h += (w - 16) + 7;
        if (c.hudShowTitle) h += 11;
        if (c.hudShowArtist) h += 10.5f;
        if (c.hudShowProgress) h += 8 + (c.hudShowTime ? 8 : 0);
        h += 17;
        return h + 5;
    }

    private void drawLarge() {
        float pad = 8, y = pad;
        if (cfg.hudShowCover) {
            float cs = W - 2 * pad;
            cover(pad, y, cs, Math.min(7, cfg.hudCorner), false);
            y += cs + 7;
        }
        float maxW = W - 2 * pad;
        if (cfg.hudShowTitle) {
            title(pad, y, maxW, 1.0f, 1);
            y += 11;
        }
        if (cfg.hudShowArtist) {
            artist(pad, y, maxW, 0.82f, 1);
            y += 10.5f;
        }
        if (cfg.hudShowProgress) {
            progress(pad, y + 3.5f, maxW);
            y += 8;
            if (cfg.hudShowTime) {
                float ta = timeA.get();
                String l = Playback.time(shownPos), rr = rightTime();
                Draw.text(g, l, pad, y, 0.7f, Col.a(cfg.hudTimeColor, C * ta), fRegular, cfg.hudTextShadow);
                Draw.text(g, rr, W - pad - Draw.width(g, rr, 0.7f, fRegular), y, 0.7f, Col.a(cfg.hudTimeColor, C * ta), fRegular, cfg.hudTextShadow);
                y += 8;
            }
        }
        controls(W * 0.5f - 22, y + 8, 12, 22, 0.55f + 0.45f * ctrlA.get());
    }

    // ------------------------------------------------------------------ pieces

    private void title(float x, float y, float maxW, float size, int align) {
        if (prev != null && change < 1.0f) {
            g.scissor(x, y - 2, maxW, 10 * size + 4);
            line(prev.title, cfg.hudTitleColor, fBold, x, y - 7 * change, maxW, size, align, C * (1 - change), false, true);
            line(cur.title, cfg.hudTitleColor, fBold, x, y + 7 * (1 - change), maxW, size, align, C * change, false, true);
            g.endScissor();
        } else {
            line(cur.title, cfg.hudTitleColor, fBold, x, y, maxW, size, align, C, true, false);
        }
    }

    private void artist(float x, float y, float maxW, float size, int align) {
        if (prev != null && change < 1.0f) {
            float k = Col.clamp01(change * 1.25f - 0.25f);
            g.scissor(x, y - 2, maxW, 10 * size + 4);
            line(prev.artist, cfg.hudArtistColor, fRegular, x, y - 6 * k, maxW, size, align, C * (1 - k), false, true);
            line(cur.artist, cfg.hudArtistColor, fRegular, x, y + 6 * (1 - k), maxW, size, align, C * k, false, true);
            g.endScissor();
        } else {
            line(cur.artist, cfg.hudArtistColor, fRegular, x, y, maxW, size, align, C, true, false);
        }
    }

    private void oneLine(float x, float y, float maxW, float size) {
        float k = prev != null && change < 1.0f ? change : 1.0f;
        if (k < 1.0f) {
            g.scissor(x, y - 2, maxW, 10 * size + 4);
            segs(prev, x, y - 7 * k, maxW, size, C * (1 - k), false, true);
            segs(cur, x, y + 7 * (1 - k), maxW, size, C * k, false, true);
            g.endScissor();
        } else {
            segs(cur, x, y, maxW, size, C, true, false);
        }
    }

    private void segs(Shown s, float x, float y, float maxW, float size, float alpha, boolean scroll, boolean clipped) {
        String a = cfg.hudShowTitle || !cfg.hudShowArtist ? s.title : "";
        String sep = !a.isEmpty() && cfg.hudShowArtist ? "  •  " : "";
        String b = cfg.hudShowArtist ? s.artist : "";
        float wa = Draw.width(g, a, size, fBold), ws = Draw.width(g, sep, size, fRegular), wb = Draw.width(g, b, size, fRegular);
        float total = wa + ws + wb;
        float off = scroll ? scrollOffset(total, maxW, size) : 0;
        boolean over = total > maxW + 0.5f;
        if (over && !clipped) g.scissor(x, y - 2, maxW, 10 * size + 4);
        float gap = 30 * size;
        for (int rep = 0; rep < (over && scroll ? 2 : 1); rep++) {
            float px = x - off + rep * (total + gap);
            if (px > x + maxW) break;
            Draw.text(g, a, px, y, size, Col.a(cfg.hudTitleColor, alpha), fBold, cfg.hudTextShadow);
            Draw.text(g, sep, px + wa, y, size, Col.a(cfg.hudTimeColor, alpha), fRegular, cfg.hudTextShadow);
            Draw.text(g, b, px + wa + ws, y, size, Col.a(cfg.hudArtistColor, alpha), fRegular, cfg.hudTextShadow);
        }
        if (over && !clipped) {
            g.endScissor();
            fades(x, y, maxW, size, off > 0.5f);
        }
    }

    private void line(String s, int rgb, UiFont font, float x, float y, float maxW, float size, int align, float alpha, boolean scroll, boolean clipped) {
        if (s == null || s.isEmpty() || alpha <= 0.02f) return;
        float w = Draw.width(g, s, size, font);
        if (w <= maxW + 0.5f) {
            Draw.text(g, s, align == 1 ? x + (maxW - w) * 0.5f : x, y, size, Col.a(rgb, alpha), font, cfg.hudTextShadow);
            return;
        }
        float off = scroll ? scrollOffset(w, maxW, size) : 0;
        if (!clipped) g.scissor(x, y - 2, maxW, 10 * size + 4);
        float gap = 30 * size;
        Draw.text(g, s, x - off, y, size, Col.a(rgb, alpha), font, cfg.hudTextShadow);
        if (scroll && x - off + w + gap < x + maxW) Draw.text(g, s, x - off + w + gap, y, size, Col.a(rgb, alpha), font, cfg.hudTextShadow);
        if (!clipped) {
            g.endScissor();
            fades(x, y, maxW, size, off > 0.5f);
        }
    }

    /** Waits, glides through the whole text at constant speed (eased at both ends), starts over. */
    private float scrollOffset(float w, float maxW, float size) {
        if (w <= maxW + 0.5f) return 0;
        float gap = 30 * size;
        float speed = Math.max(4, cfg.hudScrollSpeed);
        double travel = (w + gap) / speed * 1000.0;
        double cycle = cfg.hudScrollPause + travel;
        double tm = since % cycle;
        if (tm < cfg.hudScrollPause) return 0;
        double k = (tm - cfg.hudScrollPause) / travel;
        double e = k < 0.08 ? k * k / 0.16 : (k > 0.92 ? 0.92 - (1.0 - k) * (1.0 - k) / 0.16 : k - 0.04);
        return (float) (e / 0.92 * (w + gap));
    }

    /** Soft edges of a clipped line, fading into the card colour. */
    private void fades(float x, float y, float maxW, float size, boolean left) {
        if (bgA <= 0.01f) return;
        float h = 10 * size + 2;
        float a = Math.min(1, bgA * 1.1f) * A;
        int cl = bgRgb, cr = bgRgb;
        if (cfg.hudCoverTint) {
            cl = Col.mixRgb(bgRgb | 0xFF000000, accent | 0xFF000000, 0.2f * (1 - Col.clamp01(x / W))) & 0xFFFFFF;
            cr = Col.mixRgb(bgRgb | 0xFF000000, accent | 0xFF000000, 0.2f * (1 - Col.clamp01((x + maxW) / W))) & 0xFFFFFF;
        }
        if (left) Draw.fadeH(g, x, y - 1, 6, h, Col.a(cl, a), false);
        Draw.fadeH(g, x + maxW - 9, y - 1, 9, h, Col.a(cr, a), true);
    }

    private void cover(float x, float y, float s, float r, boolean spinning) {
        float press = 1 - 0.06f * (1 - playA.get()) * (cfg.hudPauseDim ? 1 : 0);
        float d = s * (1 - press) * 0.5f;
        x += d;
        y += d;
        s *= press;
        boolean round = spinning || r >= s * 0.49f;
        if (prev != null && change < 1.0f && prev.art != null) {
            coverTex(prev.art, x, y, s, round, spinning, C * (1 - change));
        }
        float a = prev != null && change < 1.0f ? change : 1.0f;
        if (cur.art != null) {
            coverTex(cur.art, x, y, s, round, spinning, C * a);
        } else {
            placeholder(x, y, s, round ? s / 2 : r, C * a);
        }
        if (!round) Draw.outline(g, x, y, s, s, s * 0.11f, 0.6f, Col.a(0xFFFFFF, 0.1f * A));
    }

    private void coverTex(AlbumArt.Art art, float x, float y, float s, boolean round, boolean spinning, float alpha) {
        if (alpha < 0.01f) return;
        Tex tex = round ? art.circle : art.rounded;
        if (spinning) {
            g.push();
            g.translate(x + s / 2, y + s / 2);
            g.rotate((float) Math.toRadians(spin));
            g.blit(tex, -s / 2, -s / 2, s, s, 0, 0, tex.width, tex.height, Col.a(0xFFFFFF, alpha));
            g.pop();
        } else {
            g.blit(tex, x, y, s, s, 0, 0, tex.width, tex.height, Col.a(0xFFFFFF, alpha));
        }
    }

    private void placeholder(float x, float y, float s, float r, float alpha) {
        Draw.round(g, x, y, s, s, r, Col.a(0x15171C, alpha));
        Draw.roundH(g, x, y, s, s, r, Col.a(accent, 0.42f * alpha), Col.a(accent, 0.1f * alpha));
        Draw.iconC(g, Tex.I_TAB_LYRICS, x + s / 2, y + s / 2, s * 0.5f, Col.a(0xFFFFFF, 0.85f * alpha));
    }

    private void progress(float x, float y, float w) {
        if (w < 8) return;
        if (interactive) seekRect = new float[]{g.absX(x), g.absY(y - 4), g.absX(x + w), g.absY(y + 4)};
        float sh = seekHover.to(interactive && mx >= x && mx < x + w && my >= y - 4 && my < y + 4);
        switch (cfg.hudProgress) {
            case LINE:
                progressLine(x, y - 0.8f, w, 1.6f + sh);
                return;
            case WAVE:
                waveProgress(x, y, w);
                return;
            default:
                break;
        }
        float p = progAnim;
        float h = 3 + sh;
        Draw.round(g, x, y - h / 2, w, h, h / 2, Col.a(0xFFFFFF, 0.16f * A));
        float fw = Math.max(h, w * p);
        if (p > 0.001f) {
            if (cfg.hudGlow) {
                Draw.round(g, x - 1.5f, y - h / 2 - 1.5f, fw + 3, h + 3, (h + 3) / 2, Col.a(accent, 0.2f * C * (0.5f + 0.5f * playA.get())));
            }
            Draw.roundH(g, x, y - h / 2, fw, h, h / 2, Col.a(Col.darken(accent, 0.18f), C), Col.a(accent, C));
        }
        float k = ctrlA.get();
        if (k > 0.02f) Draw.circle(g, x + w * p, y, (2.6f + sh) * k, Col.a(0xFFFFFF, C));
    }

    private void waveProgress(float x, float y, float w) {
        float px = x + w * progAnim;
        Draw.round(g, px, y - 0.6f, x + w - px, 1.2f, 0.6f, Col.a(0xFFFFFF, 0.16f * A));
        float amp = 1.7f * playA.get();
        double phase = (now % 100000L) / 1000.0 * 5.5;
        int fill = Col.a(accent, C);
        if (px - x > 0.5f) {
            int n = Math.max(2, (int) ((px - x) / 0.7f));
            for (int i = 0; i <= n; i++) {
                float wx = x + (px - x) * i / n;
                float wy = y + (float) Math.sin(wx * 0.55 - phase) * amp * Math.min(1, (wx - x) / 6);
                if (cfg.hudGlow) Draw.circle(g, wx, wy, 1.7f, Col.a(accent, 0.08f * C));
                Draw.circle(g, wx, wy, 0.75f, fill);
            }
        }
        float ky = y + (float) Math.sin(px * 0.55 - phase) * amp * Math.min(1, (px - x) / 6);
        Draw.circle(g, px, ky, 2.2f, Col.a(0xFFFFFF, C));
    }

    private void progressLine(float x, float y, float w, float h) {
        if (w < 6) return;
        Draw.round(g, x, y, w, h, h / 2, Col.a(0xFFFFFF, 0.14f * A));
        float fw = w * progAnim;
        if (fw > 0.3f) {
            if (cfg.hudGlow) Draw.round(g, x - 1, y - 1, fw + 2, h + 2, (h + 2) / 2, Col.a(accent, 0.2f * C * playA.get()));
            Draw.round(g, x, y, Math.max(h, fw), h, h / 2, Col.a(accent, C));
        }
    }

    /** Four bars that dance while the music plays and settle when it pauses; bottom = y of their base. */
    private void equalizer(float x, float bottom, float maxH, float alpha) {
        double tm = (now % 1000000L) / 1000.0;
        int col = Col.a(accent, C * alpha);
        float pl = playA.get();
        for (int i = 0; i < 4; i++) {
            double v = 0.5 + 0.5 * Math.sin(tm * (5.3 + i * 1.7) + i * 1.9) * Math.sin(tm * (2.1 + i * 0.6) + i);
            float h = 2 + (maxH - 2) * (float) (0.25 + 0.75 * Math.abs(v)) * pl + (1 - pl) * (i % 2 == 0 ? 1 : 2.5f);
            Draw.round(g, x + i * 3.3f, bottom - h, 2, h, 1, col);
        }
    }

    /** Previous / play-pause / next (+ like), centred on cy. */
    private void controls(float x, float cy, float size, float gap, float alpha) {
        drewControls = true;
        Tex[] icons = {Tex.I_PREV, playing ? Tex.I_PAUSE : Tex.I_PLAY, Tex.I_NEXT, t != null && t.liked ? Tex.I_HEART_FILLED : Tex.I_HEART};
        int n = cfg.hudLikeButton && style(cfg) != HudStyle.COMPACT && style(cfg) != HudStyle.ISLAND ? 4 : 3;
        for (int i = 0; i < 4; i++) ctrlRects[i] = null;
        for (int i = 0; i < n; i++) {
            float cx = x + i * gap;
            float sz = i == 3 ? size * 0.85f : size;
            boolean hov = interactive && Math.abs(mx - cx) <= sz * 0.5f + 2 && Math.abs(my - cy) <= sz * 0.5f + 2;
            float hv = hover[i].to(hov);
            float rad = sz * 0.5f + 2.5f;
            if (i == 1 || hv > 0.02f) {
                Draw.circle(g, cx, cy, rad * (0.9f + 0.1f * hv), Col.a(i == 1 ? Col.mixRgb(0xFFFFFFFF, accent | 0xFF000000, hv) & 0xFFFFFF : 0xFFFFFF,
                        (i == 1 ? 0.1f + 0.16f * hv : 0.16f * hv) * alpha * A));
            }
            float s = sz * (1 + 0.1f * hv);
            int tint = i == 3 && t != null && t.liked ? accent : Col.mixRgb(0xFFFFFFFF, accent | 0xFF000000, hv * 0.85f) & 0xFFFFFF;
            Draw.iconC(g, icons[i], cx, cy, s, Col.a(tint, (0.78f + 0.22f * hv) * alpha * C));
            if (interactive && alpha > 0.5f) {
                float hr = sz * 0.5f + 3;
                ctrlRects[i] = new float[]{g.absX(cx - hr), g.absY(cy - hr), g.absX(cx + hr), g.absY(cy + hr)};
            }
        }
    }

    private void drawLyric(float r, float k, boolean above) {
        float h = 17;
        float lv = lyricVis.get();
        float y = above ? -h - 3 + (1 - lv) * 6 : H + 3 - (1 - lv) * 6;
        float a = A * lv;
        float rr = Math.min(r, h * 0.5f);
        if (bgA > 0.01f) {
            Draw.round(g, 0, y, W, h, rr, Col.a(bgRgb, bgA * a));
            if (cfg.hudBorder) Draw.outline(g, 0, y, W, h, rr, 1, Col.a(cfg.hudBorderColor, 0.5f * a));
            else Draw.outline(g, 0, y, W, h, rr, 0.6f, Col.a(0xFFFFFF, 0.07f * a));
        }
        float pulse = 0.75f + 0.25f * (float) Math.sin(now / 260.0);
        Draw.glow(g, 9, y + h / 2, 5, 5, Col.a(accent, 0.35f * a * pulse));
        Draw.circle(g, 9, y + h / 2, 1.8f, Col.a(accent, a));
        float tx = 15, maxW = W - tx - 8, ty = y + 4.5f, size = 0.9f;
        float in = cfg.animations ? Ease.outCubic((now - lyricAt) / 180.0f) : 1;
        g.scissor(tx, y, maxW, h);
        if (in < 1 && !lyricPrev.isEmpty()) {
            Draw.text(g, lyricPrev, tx, ty - 5 * in, size, Col.a(cfg.hudLyricsColor, a * (1 - in)), fRegular, cfg.hudTextShadow);
        }
        if (!lyricCur.isEmpty()) {
            float w = Draw.width(g, lyricCur, size, fRegular);
            float off = w > maxW ? (w - maxW) * Col.clamp01((k - 0.12f) / 0.7f) : 0;
            Draw.text(g, lyricCur, tx - off, ty + 5 * (1 - in), size, Col.a(cfg.hudLyricsColor, a * in), fRegular, cfg.hudTextShadow);
        }
        g.endScissor();
    }

    private String rightTime() {
        if (t == null) return "0:00";
        return cfg.hudShowRemaining ? "-" + Playback.time(Math.max(0, t.durationMs - shownPos)) : Playback.time(t.durationMs);
    }
}
