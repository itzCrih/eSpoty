package it.itzcrih.espoty.ui.screen.pages;

import it.itzcrih.espoty.config.ModConfig;
import it.itzcrih.espoty.config.ModConfig.ThemePreset;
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

/** Theme presets, accent colour and window look. */
public final class AppearancePage implements Page {
    // bg, surface, text for the preset cards
    private static final int[][] PRESET = {
            {0x0D0E12, 0x1C1F26, 0xF3F4F6}, {0x000000, 0x141416, 0xF5F5F7}, {0x0F131A, 0x232A35, 0xF4F7FB},
            {0x08111F, 0x16253B, 0xEEF4FF}, {0x140E12, 0x281D24, 0xFBF1F5}, {0xEEF0F4, 0xFFFFFF, 0x15171C},
    };

    public String name() { return "Appearance"; }

    public String subtitle() { return "Colours and style of eSpoty"; }

    public Tex icon() { return Tex.I_PALETTE; }

    public float draw(HubScreen hub, Ui ui, float x, float y, float w, float h) {
        ModConfig c = ModConfig.get();
        BaseGfx g = ui.g;
        ui.header("Theme", x + 2, y, w);
        float cols = w > 300 ? 3 : 2;
        float gap = 8;
        float cw = (w - gap * (cols - 1)) / cols, ch = 46;
        ThemePreset[] ps = ThemePreset.values();
        float cy = y + 11;
        for (int i = 0; i < ps.length; i++) {
            float px = x + (i % (int) cols) * (cw + gap), py = cy + (i / (int) cols) * (ch + gap);
            boolean sel = c.theme == ps[i];
            boolean hov = ui.over(px, py, cw, ch);
            if (hov) ui.hot("theme" + i);
            float hv = ui.anim("theme#h" + i).to(hov);
            float sk = ui.anim("theme#s" + i, sel ? 1 : 0, 14f).to(sel);
            int[] p = PRESET[i];
            g.push();
            g.translate(px + cw / 2, py + ch / 2 - hv);
            float s = 1 + 0.02f * hv;
            g.scale(s, s);
            g.translate(-cw / 2, -ch / 2);
            if (hv > 0.01f || sk > 0.01f) Draw.shadow(g, 0, 0, cw, ch, 6, 0.25f * Math.max(hv, sk));
            Draw.round(g, 0, 0, cw, ch, 8, Col.a(p[0], 1));
            Draw.round(g, 6, 6, cw * 0.32f, ch - 12, 5, Col.a(p[1], 1));
            Draw.round(g, cw * 0.32f + 12, 9, cw * 0.4f, 4, 2, Col.a(p[2], 0.85f));
            Draw.round(g, cw * 0.32f + 12, 17, cw * 0.25f, 3, 1.5f, Col.a(p[2], 0.4f));
            Draw.round(g, cw * 0.32f + 12, 27, cw * 0.3f, 6, 3, Col.a(Theme.accent(), 1));
            Draw.textMid(g, ps[i].label(), 10, ch - 9, 0.72f, Col.a(p[2], 0.9f), UiFont.UI_BOLD, false);
            Draw.outline(g, 0, 0, cw, ch, 8, sk > 0.5f ? 1.4f : 0.7f, Col.a(Col.mixRgb(0xFFFFFFFF, Theme.accent() | 0xFF000000, sk), 0.25f + 0.75f * Math.max(sk, hv * 0.5f)));
            if (sk > 0.01f) {
                Draw.circle(g, cw - 10, 10, 5 * sk, Col.a(Theme.accent(), 1));
                Draw.iconC(g, Tex.I_CHECK, cw - 10, 10, 6 * sk, Col.a(Theme.onAccent(), 1));
            }
            g.pop();
            if (ui.clicked(px, py, cw, ch) && !sel) {
                Sounds.tab();
                c.theme = ps[i];
                c.markDirty();
            }
        }
        float rows = (float) Math.ceil(ps.length / cols);
        float start = cy + rows * (ch + gap) + 6;
        Form f = new Form(ui, x, start, w);
        f.group("ap.accent", "Accent colour");
        c.accentMode = f.segmented("ap.amode", c.accentMode, ModConfig.AccentMode.values());
        if (c.accentMode == ModConfig.AccentMode.CUSTOM) c.accentColor = f.color("ap.acolor", "Custom accent", null, c.accentColor);
        f.group("ap.window", "Window");
        c.windowOpacity = f.slider("ap.wop", "Window opacity", c.windowOpacity, 40, 100, "%");
        c.backdropDim = f.slider("ap.dim", "Darken the game behind", c.backdropDim, 0, 90, "%");
        c.coverBackdrop = f.toggle("ap.cback", "Album colour glow", "The window glows with the colours of the cover", c.coverBackdrop);
        c.uiFont = f.choice("ap.font", "Interface font", null, c.uiFont, ModConfig.TextFont.values());
        f.group("ap.motion", "Motion & sound");
        c.animations = f.toggle("ap.anim", "Animations", null, c.animations);
        c.uiSounds = f.toggle("ap.sounds", "Interface sounds", null, c.uiSounds);
        return start - y + f.end();
    }
}
