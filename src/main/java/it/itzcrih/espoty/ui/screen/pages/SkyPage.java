package it.itzcrih.espoty.ui.screen.pages;

import it.itzcrih.espoty.config.ModConfig;
import it.itzcrih.espoty.ui.anim.Frame;
import it.itzcrih.espoty.ui.gfx.BaseGfx;
import it.itzcrih.espoty.ui.gfx.Col;
import it.itzcrih.espoty.ui.gfx.Draw;
import it.itzcrih.espoty.ui.gfx.Tex;
import it.itzcrih.espoty.ui.gfx.UiFont;
import it.itzcrih.espoty.ui.screen.HubScreen;
import it.itzcrih.espoty.ui.screen.Page;
import it.itzcrih.espoty.ui.sky.SkyLyrics;
import it.itzcrih.espoty.ui.theme.Theme;
import it.itzcrih.espoty.ui.widget.Ui;

/** Sky lyrics: lyrics floating in the world (or on screen), with a live preview. */
public final class SkyPage implements Page {

    public String name() { return "Sky Lyrics"; }

    public String subtitle() { return "Lyrics floating in the air around you"; }

    public Tex icon() { return Tex.I_TAB_SKY; }

    public float draw(HubScreen hub, Ui ui, float x, float y, float w, float h) {
        ModConfig c = ModConfig.get();
        BaseGfx g = ui.g;

        // preview: a little night sky with the lyrics floating in it
        float ph = 92;
        Draw.roundV(g, x, y, w, ph, 9, Col.a(0x0A1022, 1), Col.a(0x1B2240, 1));
        g.scissor(x, y, w, ph);
        for (int i = 0; i < 26; i++) {
            float sx = x + (i * 97 % 100) / 100f * w, sy = y + (i * 53 % 70) / 100f * ph;
            float tw = 0.5f + 0.5f * (float) Math.sin(Frame.time() * (1.2 + i % 5 * 0.3) + i);
            Draw.circle(g, sx, sy, 0.6f + 0.4f * tw, Col.a(0xFFFFFF, 0.25f + 0.5f * tw));
        }
        Draw.glow(g, x + w / 2, y + ph + 20, w * 0.6f, 50, Col.a(Theme.accent(), 0.18f));
        g.fill(x, y + ph - 14, w, 14, Col.a(0x0C1A10, 1));
        if (c.skyEnabled) {
            SkyLyrics.renderPreview(g, x + w / 2, y + ph * 0.52f, 1.25f);
        } else {
            Draw.textCentered(g, "Sky lyrics are off", x + w / 2, y + ph / 2, 1f, Col.a(0xFFFFFF, 0.6f), UiFont.bold(), false);
        }
        g.endScissor();
        Draw.outline(g, x, y, w, ph, 9, 0.6f, Col.a(0xFFFFFF, 0.06f));
        Draw.text(g, "PREVIEW", x + 8, y + 7, 0.62f, Col.a(0xFFFFFF, 0.35f), UiFont.UI_BOLD, false);

        Form f = new Form(ui, x, y + ph + 10, w);
        f.group("sky.general", "General");
        c.skyEnabled = f.toggle("sky.on", "Sky lyrics", "Show the lyrics while you play", c.skyEnabled);
        if (it.itzcrih.espoty.ui.sky.SkyLyrics.worldSupported) {
            c.skyMode = f.choice("sky.mode", "Where", null, c.skyMode, ModConfig.SkyMode.values());
        }
        ModConfig.SkyMode mode = it.itzcrih.espoty.ui.sky.SkyLyrics.worldSupported ? c.skyMode : ModConfig.SkyMode.SCREEN;
        if (mode != ModConfig.SkyMode.SCREEN) {
            c.skyPlacement = f.choice("sky.place", "Placement", null, c.skyPlacement, ModConfig.SkyPlacement.values());
            if (c.skyPlacement == ModConfig.SkyPlacement.ALTERNATE || c.skyPlacement == ModConfig.SkyPlacement.LEFT || c.skyPlacement == ModConfig.SkyPlacement.RIGHT) {
                c.skySideSpread = f.slider("sky.spread", "Distance from the centre", c.skySideSpread, 0, 40, "°");
            }
        }
        c.skyChunks = f.toggle("sky.chunks", "Rhythmic chunks", "Long lines are split into short phrases", c.skyChunks);
        c.skyTitleBanner = f.toggle("sky.banner", "Song title on track change", null, c.skyTitleBanner);
        c.skyNotes = f.toggle("sky.notes", "Music notes when nobody sings", null, c.skyNotes);
        c.skyOffsetMs = Math.round(f.sliderF("sky.offset", "Timing offset", c.skyOffsetMs, -2000, 2000, 50, v -> (v > 0 ? "+" : "") + Math.round(v) + " ms"));

        if (mode != ModConfig.SkyMode.SCREEN) {
            f.group("sky.world", "In the world");
            c.skyDistance = f.sliderF("sky.dist", "Distance", c.skyDistance, 2, 12, 0.1f, v -> String.format("%.1f blocks", v));
            c.skyHeight = f.sliderF("sky.height", "Height", c.skyHeight, -2, 6, 0.1f, v -> String.format("%+.1f", v));
            c.skyScale = f.slider("sky.scale", "Text size", c.skyScale, 30, 250, "%");
            c.skyStack = f.slider("sky.stack", "Lines kept in the air", c.skyStack, 1, 5, "");
            c.skyFollow = f.toggle("sky.follow", "Follow the camera", "Lines move with you instead of staying where they appeared", c.skyFollow);
            if (c.skyFollow) {
                c.skySplit = f.toggle("sky.split", "Left and right", "Lines alternate between two sides, keeping the centre of the view clear", c.skySplit);
                if (c.skySplit) c.skySideSpread = f.slider("sky.spread2", "Gap from the centre", c.skySideSpread, 0, 40, "°");
            }
            c.skyBillboard = f.toggle("sky.bill", "Always face me", null, c.skyBillboard);
            c.skySeeThrough = f.toggle("sky.xray", "Visible through blocks", null, c.skySeeThrough);
        }
        if (mode != ModConfig.SkyMode.WORLD) {
            f.group("sky.screen", "On screen");
            c.skyScreenY = f.slider("sky.sy", "Vertical position", c.skyScreenY, 5, 95, "%");
            c.skyScreenSize = f.slider("sky.ss", "Text size", c.skyScreenSize, 50, 200, "%");
            c.skySplit = f.toggle("sky.split.s", "Left and right", "Lines alternate between two sides, keeping the centre of the view clear", c.skySplit);
        }

        f.group("sky.anim", "Animation");
        c.skyIntro = f.choice("sky.intro", "Words appear", null, c.skyIntro, ModConfig.SkyIntro.values());
        c.skyOutro = f.choice("sky.outro", "Lines leave", null, c.skyOutro, ModConfig.SkyOutro.values());
        c.skyBounce = f.toggle("sky.bounce", "Pulse with the words", null, c.skyBounce);

        f.group("sky.fx", "Effects");
        c.skyHighlight = f.toggle("sky.hl", "Light up sung words", null, c.skyHighlight);
        c.skyGlow = f.toggle("sky.glow", "Glow", null, c.skyGlow);
        if (c.skyGlow) {
            c.skyGlowStrength = f.slider("sky.gs", "Glow strength", c.skyGlowStrength, 0, 100, "%");
            c.skyGlowSize = f.slider("sky.gz", "Glow size", c.skyGlowSize, 50, 200, "%");
            c.skyRays = f.toggle("sky.rays", "Light rays", null, c.skyRays);
        }
        c.skySparks = f.toggle("sky.sparks", "Sparkles", null, c.skySparks);

        f.group("sky.colors", "Colours & font");
        c.skyFont = f.choice("sky.font", "Font", null, c.skyFont, ModConfig.LyricFont.values());
        c.skyColorMode = f.choice("sky.cmode", "Colours", null, c.skyColorMode, ModConfig.SkyColorMode.values());
        c.skyTextColor = f.color("sky.tc", "Text", null, c.skyTextColor);
        if (c.skyColorMode == ModConfig.SkyColorMode.CUSTOM) {
            c.skySungColor = f.color("sky.sc", "Sung words", null, c.skySungColor);
            c.skyGlowColor = f.color("sky.gc", "Glow", null, c.skyGlowColor);
        }
        c.skyShadow = f.toggle("sky.shadow", "Text shadow", null, c.skyShadow);
        if (c.skyShadow) c.skyShadowColor = f.color("sky.shc", "Shadow colour", null, c.skyShadowColor);
        float end = f.end();
        float ry = y + ph + 10 + end + 8;
        if (ui.button("sky.reset", x + w - 120, ry, 120, 18, "Reset sky lyrics", null, Ui.Style.DANGER, true)) {
            c.resetSection("sky");
        }
        return ry + 22 - y;
    }
}
