package it.itzcrih.espoty.ui.screen;

import it.itzcrih.espoty.config.ModConfig;
import it.itzcrih.espoty.core.Playback;
import it.itzcrih.espoty.platform.Mc;
import it.itzcrih.espoty.ui.anim.Anim;
import it.itzcrih.espoty.ui.anim.Ease;
import it.itzcrih.espoty.ui.anim.Frame;
import it.itzcrih.espoty.ui.art.AlbumArt;
import it.itzcrih.espoty.ui.gfx.BaseGfx;
import it.itzcrih.espoty.ui.gfx.Col;
import it.itzcrih.espoty.ui.gfx.Draw;
import it.itzcrih.espoty.ui.gfx.Tex;
import it.itzcrih.espoty.ui.gfx.UiFont;
import it.itzcrih.espoty.ui.screen.pages.AppearancePage;
import it.itzcrih.espoty.ui.screen.pages.HudPage;
import it.itzcrih.espoty.ui.screen.pages.LyricsPage;
import it.itzcrih.espoty.ui.screen.pages.NowPlayingPage;
import it.itzcrih.espoty.ui.screen.pages.QueuePage;
import it.itzcrih.espoty.ui.screen.pages.SettingsPage;
import it.itzcrih.espoty.ui.screen.pages.SkyPage;
import it.itzcrih.espoty.ui.theme.AlbumPalette;
import it.itzcrih.espoty.ui.theme.Theme;
import it.itzcrih.espoty.ui.widget.Sounds;
import it.itzcrih.espoty.ui.widget.Ui;

/** The eSpoty hub: a floating window with a sidebar of pages. */
public final class HubScreen extends UiScreen {
    private static int lastPage;

    public final Page[] pages = {
            new NowPlayingPage(), new LyricsPage(), new QueuePage(),
            new HudPage(), new SkyPage(), new AppearancePage(), new SettingsPage(),
    };
    private int page;
    private int prevPage = -1;
    private long pageAt;
    private final Anim open = new Anim(0, 13f);
    private final Anim navSel = new Anim(0, 16f);

    // window rectangle (for pages that need it)
    public float wx, wy, ww, wh;

    public HubScreen() {
        this(lastPage);
    }

    public HubScreen(int page) {
        this.page = Math.max(0, Math.min(pages.length - 1, page));
        navSel.snap(this.page);
        pages[this.page].onShow();
        Sounds.open();
    }

    public void select(int p) {
        if (p == page) return;
        prevPage = page;
        page = p;
        lastPage = p;
        pageAt = Frame.now();
        ui.closePopup();
        ui.unfocus();
        pages[p].onShow();
        Sounds.tab();
    }

    @Override
    protected void onClosing() {
        Sounds.close();
    }

    @Override
    protected void render(BaseGfx g, float mx, float my) {
        ModConfig cfg = ModConfig.get();
        float o = open.to(closing ? 0 : 1);
        if (closing) o = Math.min(o, 1 - closingProgress());
        float e = Ease.outCubic(o);

        // backdrop: dim + album coloured light
        g.alpha = e;
        Draw.rect(g, 0, 0, width, height, Col.a(0x000000, cfg.backdropDim / 100.0f));
        if (cfg.coverBackdrop) {
            int c1 = AlbumPalette.active() ? AlbumPalette.vivid() : Theme.accent();
            int c2 = AlbumPalette.active() ? AlbumPalette.second() : Theme.accent2();
            float t = Frame.time();
            Draw.glow(g, width * (0.22f + 0.05f * (float) Math.sin(t * 0.3)), height * 0.25f, width * 0.45f, height * 0.6f, Col.a(c1, 0.22f));
            Draw.glow(g, width * (0.8f + 0.05f * (float) Math.cos(t * 0.25)), height * 0.8f, width * 0.45f, height * 0.6f, Col.a(c2, 0.16f));
        }

        // window
        ww = Math.min(580, width - 24);
        wh = Math.min(350, height - 24);
        wx = (width - ww) / 2;
        wy = (height - wh) / 2;
        float s = 0.94f + 0.06f * Ease.outBack(o);
        g.push();
        g.translate(width / 2.0f, height / 2.0f + (1 - e) * 8);
        g.scale(s, s);
        g.translate(-width / 2.0f, -height / 2.0f);

        float r = 12;
        Draw.shadow(g, wx, wy, ww, wh, 22, 0.55f);
        Draw.round(g, wx, wy, ww, wh, r, Col.a(Theme.bg, Theme.windowAlpha() / 255.0f));
        if (cfg.coverBackdrop) {
            int c1 = AlbumPalette.active() ? AlbumPalette.vivid() : Theme.accent();
            g.scissor(wx, wy, ww, wh);
            Draw.glow(g, wx + ww * 0.85f, wy + 10, ww * 0.5f, wh * 0.55f, Col.a(c1, Theme.light ? 0.10f : 0.12f));
            g.endScissor();
        }
        Draw.outline(g, wx, wy, ww, wh, r, 0.7f, Col.a(Theme.light ? 0x000000 : 0xFFFFFF, Theme.light ? 0.08f : 0.07f));

        boolean compact = ww < 430;
        float sideW = compact ? 42 : 126;
        drawSidebar(g, wx, wy, sideW, wh, r, compact);

        // content
        float cx = wx + sideW + 16, cw = ww - sideW - 32;
        float hy = wy + 14;
        Page p = pages[page];
        float pk = cfg.animations ? Ease.outCubic((Frame.now() - pageAt) / 170.0f) : 1;
        Draw.text(g, p.name(), cx, hy + (1 - pk) * 4, 1.45f, Col.a(Theme.text, pk), UiFont.bold(), false);
        Draw.text(g, p.subtitle(), cx, hy + 15 + (1 - pk) * 4, 0.78f, Col.a(Theme.textMuted, pk), UiFont.regular(), false);
        if (ui.iconButton("hub.close", wx + ww - 16, wy + 16, 8, Tex.I_CLOSE, false, true, "Close (Esc)")) {
            requestClose();
        }

        float top = hy + 34;
        float ch = wy + wh - top - 10;
        g.scissor(cx - 8, top - 2, cw + 16, ch + 4);
        float off = 0;
        if (p.scrolls()) {
            float contentH = ui.state("page" + page + "#h", ch);
            off = ui.scroll("page" + page, cx - 8, top, cw + 16, ch, contentH + 8);
        }
        g.push();
        g.translate(0, (1 - pk) * 10 - off);
        float before = g.alpha;
        g.alpha = before * pk;
        float contentH = p.draw(this, ui, cx, top, cw, ch);
        g.alpha = before;
        g.pop();
        ui.setState("page" + page + "#h", contentH);
        g.endScissor();
        // soft fade at the bottom edge of scrolling content
        if (p.scrolls() && ui.state("page" + page + "#h", 0f) > ch) {
            int bgc = Col.mixRgb(Theme.bg | 0xFF000000, 0xFF000000, 0) & 0xFFFFFF;
            g.gradientV(cx - 8, wy + wh - 18, cw + 16, 8, Col.a(bgc, 0), Col.a(bgc, Theme.windowAlpha() / 255.0f));
        }
        g.pop();
        g.alpha = 1;
    }

    private void drawSidebar(BaseGfx g, float x, float y, float w, float h, float r, boolean compact) {
        Draw.round(g, x + 4, y + 4, w - 4, h - 8, r - 3, Col.a(Theme.surface, Theme.light ? 0.9f : 0.75f));
        // logo
        float ly = y + 20;
        Draw.glow(g, x + 18, ly, 14, 14, Col.a(Theme.accent(), 0.35f));
        Draw.iconC(g, Tex.I_SPOTIFY, x + 18, ly, 13, Col.a(Theme.accent(), 1));
        if (!compact) {
            Draw.textMid(g, "eSpoty", x + 30, ly, 1.15f, Col.a(Theme.text, 1), UiFont.DISPLAY, false);
        }

        // items shrink on short windows (high GUI scale); the now-playing card goes if they still don't fit
        float iy = y + 44;
        boolean card = !compact;
        float ih = Math.min(22, ((card ? y + h - 44 : y + h - 8) - iy) / pages.length);
        if (card && ih < 17) {
            card = false;
            ih = Math.min(22, (y + h - 8 - iy) / pages.length);
        }
        float sel = navSel.to(page);
        Draw.round(g, x + 9, iy + sel * ih + 1, w - 14, ih - 2, 6, Col.a(Theme.accent(), Theme.light ? 0.16f : 0.13f));
        Draw.round(g, x + 9, iy + sel * ih + 6, 2.5f, ih - 12, 1.25f, Col.a(Theme.accent(), 1));
        for (int i = 0; i < pages.length; i++) {
            float py = iy + i * ih;
            boolean hov = ui.over(x + 9, py, w - 14, ih);
            if (hov) {
                ui.hot("nav" + i);
                if (compact) ui.tooltip(pages[i].name());
            }
            float hv = ui.anim("nav#h" + i).to(hov && i != page);
            if (hv > 0.01f) Draw.round(g, x + 9, py + 1, w - 14, ih - 2, 6, Col.a(Theme.light ? 0x000000 : 0xFFFFFF, 0.04f * hv));
            boolean act = i == page;
            float ak = ui.anim("nav#a" + i, act ? 1 : 0, 14f).to(act);
            int c = Col.mixRgb(Col.mixRgb(Theme.textDim | 0xFF000000, Theme.text | 0xFF000000, hv), Theme.text | 0xFF000000, ak) & 0xFFFFFF;
            int ic = Col.mixRgb(c | 0xFF000000, Theme.accent() | 0xFF000000, ak) & 0xFFFFFF;
            float icx = compact ? x + w / 2 + 2 : x + 24;
            Draw.iconC(g, pages[i].icon(), icx + 1.5f * hv, py + ih / 2, 9, Col.a(ic, 1));
            if (!compact) Draw.textMid(g, pages[i].name(), x + 36 + 1.5f * hv, py + ih / 2, 0.88f, Col.a(c, 1), act ? UiFont.bold() : UiFont.regular(), false);
            if (ui.clicked(x + 9, py, w - 14, ih)) select(i);
        }

        // now playing mini card at the bottom
        Playback.Track t = Playback.current();
        float by = y + h - 40;
        if (card) {
            Draw.round(g, x + 9, by, w - 14, 30, 7, Col.a(Theme.surface2, 1));
            if (t != null) {
                AlbumArt.Art a = Playback.art();
                if (a != null) g.blit(a.rounded, x + 13, by + 4, 22, 22, 0, 0, a.rounded.width, a.rounded.height, 0xFFFFFFFF);
                else Draw.round(g, x + 13, by + 4, 22, 22, 4, Col.a(Theme.accent(), 0.4f));
                float tw = w - 14 - 34;
                Draw.text(g, Draw.ellipsize(g, t.title, tw, 0.78f, UiFont.bold()), x + 39, by + 7, 0.78f, Col.a(Theme.text, 1), UiFont.bold(), false);
                Draw.text(g, Draw.ellipsize(g, t.artist, tw, 0.7f, UiFont.regular()), x + 39, by + 17, 0.7f, Col.a(Theme.textMuted, 1), UiFont.regular(), false);
                float pw = (w - 22) * Playback.progress();
                Draw.round(g, x + 13, by + 28, w - 22, 1.2f, 0.6f, Col.a(Theme.light ? 0x000000 : 0xFFFFFF, 0.08f));
                Draw.round(g, x + 13, by + 28, Math.max(1.2f, pw), 1.2f, 0.6f, Col.a(Theme.accent(), 1));
                if (ui.clicked(x + 9, by, w - 14, 30)) select(0);
            } else {
                boolean on = Playback.spotifyRunning();
                Draw.circle(g, x + 20, by + 15, 2.5f, Col.a(on ? 0x2BD46A : 0xE5484D, 1));
                Draw.textMid(g, on ? "Spotify is idle" : "Spotify not found", x + 28, by + 15, 0.76f, Col.a(Theme.textDim, 1), UiFont.regular(), false);
            }
        }
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (super.keyPressed(key, scan, mods)) return true;
        if (!ui.hasFocus()) {
            if (key == 32) { // space: play / pause
                Playback.togglePlay();
                return true;
            }
            if (key == 258) { // tab
                select((page + ((mods & 1) != 0 ? pages.length - 1 : 1)) % pages.length);
                return true;
            }
            if (Mc.isOpenKey(key, scan)) {
                requestClose();
                return true;
            }
        }
        return false;
    }

    @Override
    public void tick() {
        Playback.art();
    }
}
