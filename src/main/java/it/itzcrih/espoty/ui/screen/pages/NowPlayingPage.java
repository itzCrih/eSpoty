package it.itzcrih.espoty.ui.screen.pages;

import it.itzcrih.espoty.core.Playback;
import it.itzcrih.espoty.lyrics.LyricLine;
import it.itzcrih.espoty.spotify.SpotifyStateManager;
import it.itzcrih.espoty.ui.anim.Anim;
import it.itzcrih.espoty.ui.anim.Ease;
import it.itzcrih.espoty.ui.anim.Frame;
import it.itzcrih.espoty.ui.art.AlbumArt;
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

import java.util.List;

/** Big cover, title, seek bar, transport controls and volume. */
public final class NowPlayingPage implements Page {
    private final Anim prog = new Anim(0, 14f);
    private final Anim playK = new Anim(0, 12f);
    private String lastKey = "";
    private long changeAt;
    private AlbumArt.Art prevArt, curArt;
    private boolean seeking;
    private float seekP;
    private int volumeDrag = -1;

    public String name() { return "Now Playing"; }

    public String subtitle() { return Playback.spotifyRunning() ? "Connected to Spotify on this PC" : "Waiting for the Spotify app"; }

    public Tex icon() { return Tex.I_TAB_PLAYER; }

    public boolean scrolls() { return false; }

    public float draw(HubScreen hub, Ui ui, float x, float y, float w, float h) {
        BaseGfx g = ui.g;
        Playback.Track t = Playback.current();
        if (t == null) {
            empty(ui, x, y, w, h);
            return h;
        }
        if (!t.key.equals(lastKey)) {
            lastKey = t.key;
            changeAt = Frame.now();
            prevArt = curArt;
        }
        AlbumArt.Art art = Playback.art();
        if (art != null) curArt = art;
        float ck = Ease.outCubic((Frame.now() - changeAt) / 280.0f);
        float pl = playK.to(t.playing);

        // cover
        float cs = Math.min(h - 6, Math.min(w * 0.42f, 168));
        float cx = x, cy = y + (h - cs) / 2 - 4;
        float breathe = 1 - 0.035f * (1 - pl);
        float ds = cs * breathe;
        float dx = cx + (cs - ds) / 2, dy = cy + (cs - ds) / 2;
        Draw.glow(g, dx + ds / 2, dy + ds * 0.62f, ds * 0.75f, ds * 0.6f, Col.a(Theme.accent(), 0.30f + 0.1f * pl));
        Draw.shadow(g, dx, dy, ds, ds, 12, 0.5f);
        if (prevArt != null && ck < 1) g.blit(prevArt.rounded, dx, dy, ds, ds, 0, 0, 256, 256, Col.a(0xFFFFFF, 1 - ck));
        if (curArt != null && curArt.url.equals(t.artUrl)) {
            float s = 0.96f + 0.04f * ck;
            g.push();
            g.translate(dx + ds / 2, dy + ds / 2);
            g.scale(s, s);
            g.blit(curArt.rounded, -ds / 2, -ds / 2, ds, ds, 0, 0, 256, 256, Col.a(0xFFFFFF, ck));
            g.pop();
        } else {
            Draw.roundV(g, dx, dy, ds, ds, ds * 0.11f, Col.a(Theme.accent(), 0.5f), Col.a(Theme.accent2(), 0.25f));
            Draw.iconC(g, Tex.I_TAB_LYRICS, dx + ds / 2, dy + ds / 2, ds * 0.35f, Col.a(0xFFFFFF, 0.9f));
        }

        // info column
        float ix = cx + cs + 18, iw = x + w - ix;
        float ty = cy + 4;
        float slide = (1 - ck) * 8;
        UiFont bold = UiFont.bold();
        List<String> titleLines = Draw.wrap(g, t.title, iw - 22, 1.55f, bold);
        if (titleLines.size() > 2) {
            titleLines = titleLines.subList(0, 2);
            titleLines.set(1, Draw.ellipsize(g, titleLines.get(1) + "…", iw - 22, 1.55f, bold));
        }
        for (String l : titleLines) {
            Draw.text(g, l, ix + slide, ty, 1.55f, Col.a(Theme.text, ck), bold, false);
            ty += 15;
        }
        Draw.text(g, Draw.ellipsize(g, t.artist, iw, 1.0f, UiFont.regular()), ix + slide * 0.6f, ty + 2, 1.0f, Col.a(Theme.textDim, ck), UiFont.regular(), false);
        if (t.album != null && !t.album.isEmpty()) {
            Draw.text(g, Draw.ellipsize(g, t.album, iw, 0.8f, UiFont.regular()), ix + slide * 0.3f, ty + 14, 0.8f, Col.a(Theme.textMuted, ck), UiFont.regular(), false);
        }
        if (ui.iconButton("np.like", x + w - 8, cy + 9, 10, t.liked ? Tex.I_HEART_FILLED : Tex.I_HEART, t.liked, true, t.liked ? "Remove from liked" : "Like")) {
            Playback.toggleLike();
        }

        // lyric peek
        List<LyricLine> lines = Playback.lyrics();
        long pos = Playback.position();
        int li = Playback.lineAt(lines, pos + 150);
        String cur = li >= 0 ? lines.get(li).getText() : "";
        if (cur != null && !cur.trim().isEmpty()) {
            float ly = ty + 30;
            Draw.circle(g, ix + 3, ly + 4, 1.8f, Col.a(Theme.accent(), 1));
            Draw.text(g, Draw.ellipsize(g, cur.trim(), iw - 12, 0.85f, UiFont.regular()), ix + 10, ly, 0.85f, Col.a(Theme.textDim, 1), UiFont.regular(), false);
        }

        // seek bar
        float sy = cy + cs - 48;
        float bw = iw;
        float p = t.durationMs > 0 ? Math.max(0, Math.min(1, pos / (float) t.durationMs)) : 0;
        boolean overBar = ui.over(ix - 2, sy - 6, bw + 4, 12);
        if (t.canSeek && ui.clicked(ix - 2, sy - 6, bw + 4, 12)) seeking = true;
        if (seeking) {
            if (!ui.mouseDown()) {
                seeking = false;
                Playback.seek((long) (seekP * t.durationMs));
                prog.snap(seekP);
                Sounds.click();
            } else {
                seekP = Math.max(0, Math.min(1, (ui.lmx() - ix) / bw));
            }
        }
        float shown = seeking ? seekP : prog.to(p);
        if (Math.abs(p - prog.get()) > 0.05f && !seeking) prog.snap(p);
        float hv = ui.anim("np.seek#h").to(overBar || seeking);
        float bh = 3 + 1.5f * hv;
        Draw.round(g, ix, sy - bh / 2, bw, bh, bh / 2, Col.a(Theme.light ? 0x000000 : 0xFFFFFF, 0.1f));
        Draw.roundH(g, ix, sy - bh / 2, Math.max(bh, bw * shown), bh, bh / 2, Col.a(Theme.accent2(), 1), Col.a(Theme.accent(), 1));
        Draw.glow(g, ix + bw * shown, sy, 8 * hv + 2, 8 * hv + 2, Col.a(Theme.accent(), 0.35f * hv));
        Draw.circle(g, ix + bw * shown, sy, 3 + 1.5f * hv, 0xFFFFFFFF);
        long shownMs = (long) (shown * t.durationMs);
        Draw.text(g, Playback.time(shownMs), ix, sy + 6, 0.75f, Col.a(Theme.textMuted, 1), UiFont.regular(), false);
        String rt = "-" + Playback.time(Math.max(0, t.durationMs - shownMs));
        Draw.text(g, rt, ix + bw - Draw.width(g, rt, 0.75f, UiFont.regular()), sy + 6, 0.75f, Col.a(Theme.textMuted, 1), UiFont.regular(), false);

        // transport
        float ry = sy + 28;
        float mid = ix + bw / 2;
        if (ui.iconButton("np.shuffle", mid - 62, ry, 9, Tex.I_SHUFFLE, t.shuffle, t.canShuffle, "Shuffle")) Playback.toggleShuffle();
        if (ui.iconButton("np.prev", mid - 32, ry, 11, Tex.I_PREV, false, t.canPrev, "Previous")) Playback.previous();
        // big play button
        float pr = 12;
        boolean phov = ui.over(mid - pr, ry - pr, pr * 2, pr * 2);
        if (phov) ui.hot("np.play");
        float ph = ui.anim("np.play#h").to(phov);
        float pp = ui.anim("np.play#p", 0, 30f).to(phov && ui.mouseDown());
        float prr = pr * (1 + 0.06f * ph - 0.08f * pp);
        Draw.glow(g, mid, ry, prr * 2.2f, prr * 2.2f, Col.a(Theme.accent(), 0.25f + 0.2f * ph));
        Draw.circle(g, mid, ry, prr, Col.a(Col.mixRgb(Theme.accent() | 0xFF000000, 0xFFFFFFFF, 0.1f * ph), 1));
        Tex pi = t.playing ? Tex.I_PAUSE : Tex.I_PLAY;
        Draw.iconC(g, pi, mid + (t.playing ? 0 : 1), ry, prr * 0.85f, Col.a(Theme.onAccent(), 1));
        if (ui.clicked(mid - pr, ry - pr, pr * 2, pr * 2) && t.canPlayPause) {
            Sounds.click();
            Playback.togglePlay();
        }
        if (ui.iconButton("np.next", mid + 32, ry, 11, Tex.I_NEXT, false, t.canNext, "Next")) Playback.next();
        boolean rep = !"off".equals(t.repeat);
        if (ui.iconButton("np.repeat", mid + 62, ry, 9, "track".equals(t.repeat) ? Tex.I_REPEAT_ONE : Tex.I_REPEAT, rep, t.canRepeat, "Repeat")) Playback.cycleRepeat();

        // volume
        if (t.volume >= 0) {
            float vy = ry + 24;
            float vx = ix + 14, vw = Math.min(bw - 30, 120);
            Draw.iconC(g, t.volume == 0 ? Tex.I_VOLUME_MUTE : Tex.I_VOLUME, ix + 4, vy, 9, Col.a(Theme.textDim, 1));
            boolean vo = ui.over(vx - 2, vy - 5, vw + 4, 10);
            if (ui.clicked(vx - 2, vy - 5, vw + 4, 10)) volumeDrag = t.volume;
            int vol = t.volume;
            if (volumeDrag >= 0) {
                vol = Math.round(Math.max(0, Math.min(1, (ui.lmx() - vx) / vw)) * 100);
                if (!ui.mouseDown()) {
                    Playback.setVolume(vol);
                    volumeDrag = -1;
                } else if (vol != volumeDrag) {
                    volumeDrag = vol;
                }
            }
            float vk = ui.anim("np.vol#h").to(vo || volumeDrag >= 0);
            float vh = 2.5f + vk;
            Draw.round(g, vx, vy - vh / 2, vw, vh, vh / 2, Col.a(Theme.light ? 0x000000 : 0xFFFFFF, 0.1f));
            Draw.round(g, vx, vy - vh / 2, Math.max(vh, vw * vol / 100f), vh, vh / 2, Col.a(Col.mixRgb(Theme.textDim | 0xFF000000, Theme.accent() | 0xFF000000, vk), 1));
            if (vk > 0.02f) Draw.circle(g, vx + vw * vol / 100f, vy, 3.2f * vk, 0xFFFFFFFF);
            Draw.text(g, vol + "%", vx + vw + 6, vy - 3, 0.72f, Col.a(Theme.textMuted, 1), UiFont.regular(), false);
        }
        if (t.demo) {
            Draw.textRight(g, "Preview track — open Spotify to see yours", x + w, y + h - 2, 0.7f, Col.a(Theme.textMuted, 1), UiFont.regular(), false);
        }
        return h;
    }

    private void empty(Ui ui, float x, float y, float w, float h) {
        BaseGfx g = ui.g;
        float cx = x + w / 2, cy = y + h / 2 - 20;
        float pulse = 0.5f + 0.5f * (float) Math.sin(Frame.time() * 2.2);
        Draw.glow(g, cx, cy, 40 + 6 * pulse, 40 + 6 * pulse, Col.a(Theme.accent(), 0.2f + 0.1f * pulse));
        Draw.iconC(g, Tex.I_SPOTIFY, cx, cy, 34, Col.a(Theme.accent(), 1));
        boolean running = Playback.spotifyRunning();
        Draw.textCentered(g, running ? "Nothing is playing" : "Spotify isn't running", cx, cy + 32, 1.2f, Col.a(Theme.text, 1), UiFont.bold(), false);
        Draw.textCentered(g, running ? "Play a song in the Spotify app and it shows up here." : "Open the Spotify desktop app on this PC — no login needed.",
                cx, cy + 46, 0.82f, Col.a(Theme.textMuted, 1), UiFont.regular(), false);
        if (ui.button("np.retry", cx - 55, cy + 60, 110, 20, "Reconnect", Tex.I_REFRESH, Ui.Style.SECONDARY, true)) {
            SpotifyStateManager.getInstance().fullReload();
        }
    }
}
