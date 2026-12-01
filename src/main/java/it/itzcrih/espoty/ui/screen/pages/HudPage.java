package it.itzcrih.espoty.ui.screen.pages;

import it.itzcrih.espoty.config.ModConfig;
import it.itzcrih.espoty.config.ModConfig.TextFont;
import it.itzcrih.espoty.platform.Mc;
import it.itzcrih.espoty.ui.gfx.BaseGfx;
import it.itzcrih.espoty.ui.gfx.Col;
import it.itzcrih.espoty.ui.gfx.Draw;
import it.itzcrih.espoty.ui.gfx.Tex;
import it.itzcrih.espoty.ui.gfx.UiFont;
import it.itzcrih.espoty.ui.hud.MediaHud;
import it.itzcrih.espoty.ui.screen.HubScreen;
import it.itzcrih.espoty.ui.screen.HudEditorScreen;
import it.itzcrih.espoty.ui.screen.Page;
import it.itzcrih.espoty.ui.theme.Theme;
import it.itzcrih.espoty.ui.widget.Ui;

/** Everything about the in-game now-playing HUD, with a live preview. */
public final class HudPage implements Page {

    public String name() { return "HUD"; }

    public String subtitle() { return "The now-playing card shown while you play"; }

    public Tex icon() { return Tex.I_TAB_HUD; }

    public float draw(HubScreen hub, Ui ui, float x, float y, float w, float h) {
        ModConfig c = ModConfig.get();
        BaseGfx g = ui.g;

        // live preview in a little "screen"
        float ph = 96;
        Draw.roundV(g, x, y, w, ph, 9, Col.a(Col.mixRgb(Theme.accent() | 0xFF000000, 0xFF0B0D12, 0.82f), 1), Col.a(0x0B0D12, 1));
        Draw.glow(g, x + w * 0.25f, y + ph, w * 0.4f, ph * 0.8f, Col.a(Theme.accent2(), 0.18f));
        Draw.outline(g, x, y, w, ph, 9, 0.6f, Col.a(0xFFFFFF, 0.06f));
        float[] sz = MediaHud.GAME.size(c);
        float lyr = c.hudLyrics ? 20 : 0;
        float fit = Math.min(1.0f, Math.min((w - 24) / sz[0], (ph - 14) / (sz[1] + lyr)));
        float px = x + (w - sz[0] * fit) / 2, py = y + (ph - (sz[1] + lyr) * fit) / 2;
        g.scissor(x, y, w, ph);
        MediaHud.PREVIEW.render(g, px, py + (c.hudAnchor.ay == 2 ? lyr * fit : 0), fit, ui.mx, ui.my, false, true);
        g.endScissor();
        Draw.text(g, "PREVIEW", x + 8, y + 7, 0.62f, Col.a(0xFFFFFF, 0.35f), UiFont.UI_BOLD, false);

        float by = y + ph + 8;
        float bw = (w - 6) / 2;
        if (ui.button("hud.edit", x, by, bw, 20, "Move & resize", Tex.I_MOVE, Ui.Style.PRIMARY, true)) {
            Mc.openScreen(new HudEditorScreen(true));
        }
        if (ui.button("hud.toggle", x + bw + 6, by, bw, 20, c.enabled ? "HUD is on" : "HUD is off", null, c.enabled ? Ui.Style.SECONDARY : Ui.Style.DANGER, true)) {
            c.enabled = !c.enabled;
            c.markDirty();
        }

        Form f = new Form(ui, x, by + 30, w);
        f.group("style", "Style");
        c.hudStyle = f.segmented("hud.style", c.hudStyle, ModConfig.HudStyle.values());
        c.hudScale = f.slider("hud.scale", "Size", c.hudScale, 50, 200, "%");
        c.hudWidth = f.slider("hud.width", "Width", c.hudWidth, 70, 160, "%");
        c.hudCorner = f.slider("hud.corner", "Corner roundness", c.hudCorner, 0, 16, " px");
        c.hudProgress = f.choice("hud.prog", "Progress bar", null, c.hudProgress, ModConfig.ProgressStyle.values());

        f.group("show", "Show");
        c.hudShowCover = f.toggle("hud.cover", "Cover art", null, c.hudShowCover);
        if (c.hudStyle == ModConfig.HudStyle.ISLAND && c.hudShowCover) c.hudSpinCover = f.toggle("hud.spin", "Spin like a record", null, c.hudSpinCover);
        c.hudShowTitle = f.toggle("hud.title", "Song title", null, c.hudShowTitle);
        c.hudShowArtist = f.toggle("hud.artist", "Artist", null, c.hudShowArtist);
        c.hudShowProgress = f.toggle("hud.progress", "Progress", null, c.hudShowProgress);
        c.hudShowTime = f.toggle("hud.time", "Time", null, c.hudShowTime);
        if (c.hudShowTime) c.hudShowRemaining = f.toggle("hud.remaining", "Show time left", "“-1:23” instead of the length", c.hudShowRemaining);
        c.hudEqualizer = f.toggle("hud.eq", "Equalizer", "Bars that dance with the music", c.hudEqualizer);
        c.hudLyrics = f.toggle("hud.lyrics", "Lyric line", "The line being sung, under the card", c.hudLyrics);

        f.group("look", "Look");
        c.hudBgColor = f.color("hud.bg", "Background", null, c.hudBgColor);
        c.hudBgOpacity = f.slider("hud.bgop", "Background opacity", c.hudBgOpacity, 0, 100, "%");
        c.hudCoverTint = f.toggle("hud.tint", "Colour wash", "Tints the card with the accent colour", c.hudCoverTint);
        c.hudShadow = f.toggle("hud.shadow", "Shadow", null, c.hudShadow);
        c.hudGlow = f.toggle("hud.glow", "Glowing progress", null, c.hudGlow);
        c.hudAccentBar = f.toggle("hud.bar", "Accent strip", "A thin coloured line on the left", c.hudAccentBar);
        c.hudBorder = f.toggle("hud.border", "Border", null, c.hudBorder);
        if (c.hudBorder) c.hudBorderColor = f.color("hud.borderc", "Border colour", null, c.hudBorderColor);
        c.hudPauseDim = f.toggle("hud.dim", "Dim when paused", null, c.hudPauseDim);

        f.group("text", "Text");
        c.hudFont = f.choice("hud.font", "Font", null, c.hudFont, TextFont.values());
        c.hudBoldTitle = f.toggle("hud.boldt", "Bold title", null, c.hudBoldTitle);
        c.hudTextShadow = f.toggle("hud.tshadow", "Text shadow", null, c.hudTextShadow);
        c.hudTitleColor = f.color("hud.tc", "Title colour", null, c.hudTitleColor);
        c.hudArtistColor = f.color("hud.ac", "Artist colour", null, c.hudArtistColor);
        c.hudTimeColor = f.color("hud.timec", "Time colour", null, c.hudTimeColor);
        if (c.hudLyrics) c.hudLyricsColor = f.color("hud.lc", "Lyric colour", null, c.hudLyricsColor);
        c.hudScrollSpeed = f.slider("hud.sspeed", "Long title scroll speed", c.hudScrollSpeed, 8, 90, " px/s");
        c.hudScrollPause = Math.round(f.sliderF("hud.spause", "Pause before scrolling", c.hudScrollPause / 1000f, 0, 5, 0.1f, v -> String.format("%.1f s", v)) * 1000);

        f.group("behave", "Behaviour");
        c.hudChatControls = f.toggle("hud.chat", "Controls in chat", "Open the chat to click play, skip and like", c.hudChatControls);
        if (c.hudChatControls) c.hudLikeButton = f.toggle("hud.like", "Like button", null, c.hudLikeButton);
        c.hudShowIdle = f.toggle("hud.idle", "Show when nothing plays", null, c.hudShowIdle);
        c.hudAutoHide = f.toggle("hud.autohide", "Hide when paused", null, c.hudAutoHide);
        if (c.hudAutoHide) c.hudAutoHideSeconds = f.slider("hud.ahs", "Hide after", c.hudAutoHideSeconds, 2, 60, " s");
        c.mainMenuPlayer = f.toggle("hud.menu", "Player on the title screen", null, c.mainMenuPlayer);
        float end = f.end();
        float ry = by + 30 + end + 8;
        if (ui.button("hud.reset", x + w - 110, ry, 110, 18, "Reset HUD settings", null, Ui.Style.DANGER, true)) {
            c.resetSection("hud");
        }
        return ry + 22 - y;
    }
}
