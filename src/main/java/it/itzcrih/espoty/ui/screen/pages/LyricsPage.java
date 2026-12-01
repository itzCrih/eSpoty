package it.itzcrih.espoty.ui.screen.pages;

import it.itzcrih.espoty.core.Playback;
import it.itzcrih.espoty.lyrics.LyricLine;
import it.itzcrih.espoty.ui.anim.Anim;
import it.itzcrih.espoty.ui.anim.Frame;
import it.itzcrih.espoty.ui.gfx.BaseGfx;
import it.itzcrih.espoty.ui.gfx.Col;
import it.itzcrih.espoty.ui.gfx.Draw;
import it.itzcrih.espoty.ui.gfx.Tex;
import it.itzcrih.espoty.ui.gfx.UiFont;
import it.itzcrih.espoty.ui.screen.HubScreen;
import it.itzcrih.espoty.ui.screen.Page;
import it.itzcrih.espoty.ui.theme.Theme;
import it.itzcrih.espoty.ui.widget.Sounds;
import it.itzcrih.espoty.ui.widget.Ui;

import java.util.ArrayList;
import java.util.List;

/** Synced lyrics, karaoke style: the sung line is big and lit, the view follows it smoothly. */
public final class LyricsPage implements Page {
    private final Anim scroll = new Anim(0, 7f);
    private long userScrollAt;
    private float manual;
    private String key = "";
    private final List<Anim> lineAnims = new ArrayList<>();

    public String name() { return "Lyrics"; }

    public String subtitle() {
        switch (Playback.lyricsStatus()) {
            case 1: return "Looking for lyrics…";
            case 2: return "Synced lyrics • click a line to jump there";
            case 3: return "Only unsynced lyrics were found";
            case 4: return "No lyrics found for this song";
            default: return "Play a song to see its lyrics";
        }
    }

    public Tex icon() { return Tex.I_TAB_LYRICS; }

    public boolean scrolls() { return false; }

    public float draw(HubScreen hub, Ui ui, float x, float y, float w, float h) {
        BaseGfx g = ui.g;
        Playback.Track t = Playback.current();
        if (t == null || Playback.lyricsStatus() == 0) {
            Draw.iconC(g, Tex.I_TAB_LYRICS, x + w / 2, y + h / 2 - 14, 26, Col.a(Theme.textMuted, 0.6f));
            Draw.textCentered(g, "Nothing playing", x + w / 2, y + h / 2 + 12, 1.0f, Col.a(Theme.textDim, 1), UiFont.bold(), false);
            return h;
        }
        int status = Playback.lyricsStatus();
        if (status == 1) {
            float a = Frame.time() * 4;
            for (int i = 0; i < 3; i++) {
                float k = 0.5f + 0.5f * (float) Math.sin(a - i * 0.8f);
                Draw.circle(g, x + w / 2 - 8 + i * 8, y + h / 2, 2 + k, Col.a(Theme.accent(), 0.4f + 0.6f * k));
            }
            return h;
        }
        if (status == 4) {
            Draw.iconC(g, Tex.I_TAB_LYRICS, x + w / 2, y + h / 2 - 14, 26, Col.a(Theme.textMuted, 0.6f));
            Draw.textCentered(g, "No lyrics for “" + Draw.ellipsize(g, t.title, w * 0.6f, 1f, UiFont.bold()) + "”", x + w / 2, y + h / 2 + 12, 1.0f, Col.a(Theme.textDim, 1), UiFont.bold(), false);
            Draw.textCentered(g, "LRCLIB doesn't have this track yet.", x + w / 2, y + h / 2 + 26, 0.8f, Col.a(Theme.textMuted, 1), UiFont.regular(), false);
            return h;
        }
        if (status == 3) {
            List<String> plain = Playback.plainLyrics();
            float cy = y - ui.scroll("lyr.plain", x, y, w, h, plain.size() * 13 + 10);
            g.scissor(x - 4, y, w + 8, h);
            for (String s : plain) {
                Draw.text(g, Draw.ellipsize(g, s, w - 10, 0.95f, UiFont.regular()), x, cy, 0.95f, Col.a(Theme.textDim, 1), UiFont.regular(), false);
                cy += 13;
            }
            g.endScissor();
            return h;
        }

        List<LyricLine> lines = Playback.lyrics();
        if (!t.key.equals(key)) {
            key = t.key;
            lineAnims.clear();
            scroll.snap(0);
            manual = 0;
            userScrollAt = 0;
        }
        while (lineAnims.size() < lines.size()) lineAnims.add(new Anim(0, 9f));
        long pos = Playback.position();
        int act = Playback.lineAt(lines, pos + 150);

        // layout: wrapped lines with per-line heights
        UiFont font = UiFont.bold();
        float big = 1.35f, small = 1.05f;
        float[] ys = new float[lines.size()];
        float yy = 16;
        List<List<String>> wrapped = new ArrayList<>(lines.size());
        for (int i = 0; i < lines.size(); i++) {
            String s = lines.get(i).getText() == null ? "" : lines.get(i).getText().trim();
            List<String> wl = s.isEmpty() ? java.util.Collections.singletonList("♪") : Draw.wrap(g, s, w - 24, big, font);
            wrapped.add(wl);
            ys[i] = yy;
            yy += wl.size() * 13 * big * 0.92f + 9;
        }
        float contentH = yy;

        float wheel = ui.wheel(x, y, w, h);
        if (wheel != 0) {
            userScrollAt = Frame.now();
            manual = Math.max(0, Math.min(contentH - h * 0.5f, scroll.get() - wheel * 30));
        }
        boolean follow = Frame.now() - userScrollAt > 3500L;
        float target = follow ? (act >= 0 ? ys[act] - h * 0.36f : 0) : manual;
        target = Math.max(0, Math.min(Math.max(0, contentH - h * 0.5f), target));
        float off = scroll.to(target);
        if (!follow) manual = target;

        g.scissor(x - 6, y, w + 12, h);
        for (int i = 0; i < lines.size(); i++) {
            float ly = y + ys[i] - off;
            List<String> wl = wrapped.get(i);
            float lh = wl.size() * 13 * big * 0.92f;
            if (ly + lh < y - 20 || ly > y + h + 20) continue;
            boolean isAct = i == act;
            float k = lineAnims.get(i).to(isAct);
            boolean past = i < act;
            float dist = Math.abs(i - act);
            float alpha = isAct ? 1 : Math.max(0.22f, (past ? 0.45f : 0.6f) - dist * 0.04f);
            alpha = alpha + (1 - alpha) * k;
            float size = small + (big - small) * k;
            boolean hov = ui.over(x - 6, ly - 3, w + 12, lh + 6);
            float hv = ui.anim("lyr#h" + i).to(hov);
            if (hv > 0.01f) Draw.round(g, x - 6, ly - 3, w + 12, lh + 4, 6, Col.a(Theme.light ? 0x000000 : 0xFFFFFF, 0.04f * hv));
            int c = Col.mixRgb(Theme.textDim | 0xFF000000, Theme.text | 0xFF000000, k) & 0xFFFFFF;
            float lx = x + 4 + 6 * k;
            if (k > 0.01f) {
                Draw.glow(g, x + 2, ly + lh / 2 - 2, 26, lh * 0.7f + 8, Col.a(Theme.accent(), 0.18f * k));
                Draw.round(g, x - 2, ly + 1, 2.5f, lh - 4, 1.25f, Col.a(Theme.accent(), k));
            }
            float sy = ly;
            for (String s : wl) {
                Draw.text(g, s, lx, sy, size, Col.a(c, alpha), font, false);
                if (isAct) {
                    // karaoke fill: the sung part of the line in the accent colour
                    long st = lines.get(i).getTimestampMs();
                    long en = i + 1 < lines.size() ? lines.get(i + 1).getTimestampMs() : st + 4000;
                    float prog = Math.max(0, Math.min(1, (pos - st) / (float) Math.max(400, (en - st) * 0.9f)));
                    float tw = Draw.width(g, s, size, font);
                    g.scissor(lx, sy - 2, tw * prog, 13 * size);
                    Draw.text(g, s, lx, sy, size, Col.a(Theme.accent(), alpha * k), font, false);
                    g.endScissor();
                }
                sy += 13 * big * 0.92f;
            }
            if (ui.clicked(x - 6, ly - 3, w + 12, lh + 6) && t.canSeek) {
                Sounds.click();
                Playback.seek(lines.get(i).getTimestampMs());
                userScrollAt = 0;
            }
        }
        g.endScissor();
        // edge fades
        int bg = Theme.bg;
        float wa = Theme.windowAlpha() / 255.0f;
        g.gradientV(x - 6, y, w + 12, 18, Col.a(bg, wa), Col.a(bg, 0));
        g.gradientV(x - 6, y + h - 22, w + 12, 22, Col.a(bg, 0), Col.a(bg, wa));
        if (!follow) {
            if (ui.button("lyr.follow", x + w / 2 - 40, y + h - 22, 80, 16, "Follow song", Ui.Style.SECONDARY)) {
                userScrollAt = 0;
            }
        }
        return h;
    }
}
