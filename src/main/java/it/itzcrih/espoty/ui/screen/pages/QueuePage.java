package it.itzcrih.espoty.ui.screen.pages;

import it.itzcrih.espoty.core.Playback;
import it.itzcrih.espoty.spotify.ArtworkFinder;
import it.itzcrih.espoty.spotify.SpotifyAuth;
import it.itzcrih.espoty.spotify.SpotifyStateManager;
import it.itzcrih.espoty.spotify.models.QueueItem;
import it.itzcrih.espoty.spotify.models.QueueResponse;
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
import it.itzcrih.espoty.ui.widget.Ui;

import java.util.List;

/** Up next: the playback queue (from the Spotify app bridge, or the Web API when connected). */
public final class QueuePage implements Page {
    private long lastRefresh;
    private String authStatus = "";

    public String name() { return "Queue"; }

    public String subtitle() { return "What plays next"; }

    public Tex icon() { return Tex.I_TAB_QUEUE; }

    public void onShow() {
        refresh();
    }

    private void refresh() {
        lastRefresh = Frame.now();
        SpotifyStateManager.getInstance().requestQueueRefresh();
    }

    public float draw(HubScreen hub, Ui ui, float x, float y, float w, float h) {
        BaseGfx g = ui.g;
        if (Frame.now() - lastRefresh > 5000L) refresh();
        QueueResponse q = SpotifyStateManager.getInstance().getCurrentQueue();
        float yy = y;
        if (ui.button("q.refresh", x + w - 74, yy - 30, 74, 16, "Refresh", Tex.I_REFRESH, Ui.Style.GHOST, true)) refresh();

        // currently playing row
        Playback.Track t = Playback.current();
        if (t != null) {
            ui.header("Now playing", x, yy, w);
            yy += 11;
            row(ui, "q.now", x, yy, w, Playback.art(), t.title, t.artist, Playback.time(t.durationMs), true, -1, null);
            yy += 34;
        }
        ui.header("Next up", x, yy + 2, w);
        yy += 13;
        List<QueueItem> items = q == null ? null : q.getQueue();
        if (items == null || items.isEmpty()) {
            Draw.round(g, x, yy, w, 54, 8, Col.a(Theme.surface, 0.8f));
            Draw.textMid(g, q == null ? "Loading the queue…" : "The queue is empty", x + 12, yy + 17, 0.92f, Col.a(Theme.textDim, 1), UiFont.bold(), false);
            boolean auth = SpotifyAuth.getInstance().isAuthenticated();
            Draw.textMid(g, auth ? "Add songs to the queue in Spotify." : "Tip: connect your Spotify account in Settings for the full queue.",
                    x + 12, yy + 32, 0.76f, Col.a(Theme.textMuted, 1), UiFont.regular(), false);
            if (!auth && ui.button("q.connect", x + w - 92, yy + 18, 80, 18, "Connect", Ui.Style.PRIMARY)) {
                SpotifyAuth.getInstance().startLoginFlow(s -> authStatus = s);
            }
            return yy + 60 - y;
        }
        for (int i = 0; i < items.size(); i++) {
            QueueItem it = items.get(i);
            String url = it.getAlbumArtUrl();
            if (url == null || url.isEmpty()) url = ArtworkFinder.getInstance().peekTrackArt(it.getId(), it.getName(), it.getArtists());
            AlbumArt.Art art = url == null || url.isEmpty() ? null : AlbumArt.get(url);
            final int idx = i;
            row(ui, "q.i" + i, x, yy, w, art, it.getName(), it.getArtists(), it.getDurationMs() > 0 ? it.getFormattedDuration() : "", false, i + 1, () -> {
                SpotifyStateManager.getInstance().removeQueueItem(idx);
            });
            if (ui.clicked(x, yy, w - 30, 30)) {
                SpotifyStateManager.getInstance().playQueueItem(it.getId());
            }
            yy += 32;
        }
        return yy - y;
    }

    private void row(Ui ui, String id, float x, float y, float w, AlbumArt.Art art, String title, String artist, String dur, boolean now, int n, Runnable remove) {
        BaseGfx g = ui.g;
        boolean hov = ui.over(x, y, w, 30);
        float hv = ui.anim(id + "#h").to(hov);
        Draw.round(g, x, y, w, 30, 7, Col.a(now ? Theme.surface2 : Theme.surface, now ? 1 : 0.55f + 0.45f * hv));
        if (now) Draw.roundH(g, x, y, w, 30, 7, Col.a(Theme.accent(), 0.16f), Col.a(Theme.accent(), 0.0f));
        float tx = x + 8;
        if (n > 0) {
            Draw.textCentered(g, String.valueOf(n), x + 13, y + 15, 0.75f, Col.a(Theme.textMuted, 1 - hv), UiFont.regular(), false);
            if (hv > 0.01f) Draw.iconC(g, Tex.I_PLAY, x + 13, y + 15, 7, Col.a(Theme.accent(), hv));
            tx = x + 24;
        }
        if (art != null) g.blit(art.rounded, tx, y + 4, 22, 22, 0, 0, 256, 256, 0xFFFFFFFF);
        else Draw.round(g, tx, y + 4, 22, 22, 4, Col.a(Theme.accent(), 0.25f));
        float lx = tx + 28, lw = w - (lx - x) - 50;
        Draw.text(g, Draw.ellipsize(g, title, lw, 0.88f, UiFont.bold()), lx, y + 6, 0.88f, Col.a(now ? Theme.accent() : Theme.text, 1), UiFont.bold(), false);
        Draw.text(g, Draw.ellipsize(g, artist, lw, 0.76f, UiFont.regular()), lx, y + 17, 0.76f, Col.a(Theme.textMuted, 1), UiFont.regular(), false);
        if (remove != null && hv > 0.01f) {
            if (ui.iconButton(id + ".rm", x + w - 14, y + 15, 7, Tex.I_CLOSE, false, true, "Remove")) remove.run();
        } else if (dur != null && !dur.isEmpty()) {
            Draw.textRight(g, dur, x + w - 9, y + 15, 0.75f, Col.a(Theme.textMuted, 1), UiFont.regular(), false);
        }
    }
}
