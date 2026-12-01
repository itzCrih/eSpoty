package it.itzcrih.espoty.ui.screen;

import it.itzcrih.espoty.config.ModConfig;
import it.itzcrih.espoty.config.ModConfig.Anchor;
import it.itzcrih.espoty.platform.Mc;
import it.itzcrih.espoty.ui.anim.Anim;
import it.itzcrih.espoty.ui.anim.Ease;
import it.itzcrih.espoty.ui.anim.Frame;
import it.itzcrih.espoty.ui.gfx.BaseGfx;
import it.itzcrih.espoty.ui.gfx.Col;
import it.itzcrih.espoty.ui.gfx.Draw;
import it.itzcrih.espoty.ui.gfx.Tex;
import it.itzcrih.espoty.ui.gfx.UiFont;
import it.itzcrih.espoty.ui.hud.MediaHud;
import it.itzcrih.espoty.ui.theme.Theme;
import it.itzcrih.espoty.ui.widget.Sounds;
import it.itzcrih.espoty.ui.widget.Ui;

/**
 * Drag the HUD anywhere: it snaps to the edges and the centre lines, the anchor follows the closest
 * screen region, and the corner handle (or the mouse wheel) resizes it.
 */
public final class HudEditorScreen extends UiScreen {
    private final boolean backToHub;
    private boolean dragging, resizing;
    private float grabX, grabY, startScale, startDist;
    private final Anim open = new Anim(0, 12f);
    private final Anim guideX = new Anim(0, 18f), guideY = new Anim(0, 18f);
    private boolean snapX, snapY;
    private long movedAt;

    public HudEditorScreen(boolean backToHub) {
        this.backToHub = backToHub;
        Sounds.open();
    }

    @Override
    protected void render(BaseGfx g, float mx, float my) {
        ModConfig c = ModConfig.get();
        float o = Ease.outCubic(open.to(closing ? 0 : 1));
        g.alpha = o;
        Draw.rect(g, 0, 0, width, height, Col.a(0x000000, 0.35f));
        // grid
        int step = 20;
        for (int x = step; x < width; x += step) g.fill(x, 0, 0.5f, height, Col.a(0xFFFFFF, 0.035f));
        for (int y = step; y < height; y += step) g.fill(0, y, width, 0.5f, Col.a(0xFFFFFF, 0.035f));
        // centre guides
        float gx = guideX.to(snapX && (dragging));
        float gy = guideY.to(snapY && (dragging));
        if (gx > 0.01f) g.fill(width / 2.0f - 0.5f, 0, 1, height, Col.a(Theme.accent(), 0.7f * gx));
        if (gy > 0.01f) g.fill(0, height / 2.0f - 0.5f, width, 1, Col.a(Theme.accent(), 0.7f * gy));

        float s = c.hudScale / 100.0f;
        float[] sz = MediaHud.GAME.size(c);
        float lyr = c.hudLyrics ? 20 : 0;
        float w = sz[0] * s, h = (sz[1] + lyr) * s;

        if (dragging) {
            if (!ui.mouseDown()) {
                dragging = false;
                c.markDirty();
            } else {
                place(c, mx - grabX, my - grabY, w, h);
            }
        }
        if (resizing) {
            if (!ui.mouseDown()) {
                resizing = false;
                c.markDirty();
            } else {
                float[] p = MediaHud.position(c, width, height, w, h);
                float d = (float) Math.hypot(mx - p[0], my - p[1]);
                int ns = Math.round(Math.max(50, Math.min(200, startScale * d / Math.max(10, startDist))));
                if (ns != c.hudScale) c.hudScale = ns;
            }
        }

        float[] p = MediaHud.position(c, width, height, w, h);
        boolean hov = mx >= p[0] && mx < p[0] + w && my >= p[1] && my < p[1] + h;
        float hk = ui.anim("ed.h").to(hov || dragging);
        // selection frame
        Draw.round(g, p[0] - 4, p[1] - 4, w + 8, h + 8, 8, Col.a(Theme.accent(), 0.06f + 0.06f * hk));
        Draw.outline(g, p[0] - 4, p[1] - 4, w + 8, h + 8, 8, 1, Col.a(Theme.accent(), 0.45f + 0.5f * hk));
        MediaHud.GAME.renderAnchored(g, width, height, -1000, -1000, false, true);

        // resize handle
        float hx = p[0] + w + 4, hy = p[1] + h + 4;
        boolean hh = Math.abs(mx - hx) < 7 && Math.abs(my - hy) < 7;
        float hhk = ui.anim("ed.rh").to(hh || resizing);
        Draw.circle(g, hx, hy, 4.5f + 1.5f * hhk, Col.a(Theme.accent(), 1));
        Draw.circle(g, hx, hy, 2 + hhk, 0xFFFFFFFF);

        // info bar
        String info = c.hudAnchor.label() + "  •  " + c.hudScale + "%  •  drag to move, wheel or corner to resize";
        float iw = Draw.width(g, info, 0.8f, UiFont.regular()) + 20;
        float iy = p[1] + h + 14 > height - 40 ? p[1] - 26 : height - 30;
        float ix = (width - iw) / 2;
        Draw.shadow(g, ix, iy, iw, 18, 8, 0.4f);
        Draw.round(g, ix, iy, iw, 18, 9, Col.a(Theme.surface2, 0.96f));
        Draw.textCentered(g, info, width / 2.0f, iy + 9, 0.8f, Col.a(Theme.textDim, 1), UiFont.regular(), false);

        // buttons
        float bx = width - 10;
        if (ui.button("ed.done", bx - 70, 10, 70, 20, "Done", Tex.I_CHECK, Ui.Style.PRIMARY, true)) requestClose();
        if (ui.button("ed.reset", bx - 150, 10, 74, 20, "Reset", Tex.I_REFRESH, Ui.Style.SECONDARY, true)) {
            c.hudAnchor = Anchor.TOP_RIGHT;
            c.hudOffsetX = 6;
            c.hudOffsetY = 6;
            c.hudScale = 100;
            c.markDirty();
        }
        // style quick switch
        c.hudStyle = ui.segmented("ed.style", 10, 10, 200, 20, c.hudStyle, ModConfig.HudStyle.values());

        // start dragging / resizing
        if (ui.clicked(hx - 7, hy - 7, 14, 14)) {
            resizing = true;
            startScale = c.hudScale;
            startDist = (float) Math.hypot(mx - p[0], my - p[1]);
        } else if (ui.clicked(p[0], p[1], w, h)) {
            dragging = true;
            grabX = mx - p[0];
            grabY = my - p[1];
            Sounds.click();
        }
        float wheel = ui.wheel(0, 0, width, height);
        if (wheel != 0) {
            c.hudScale = Math.max(50, Math.min(200, c.hudScale + (wheel > 0 ? 5 : -5)));
            c.markDirty();
        }
        g.alpha = 1;
    }

    /** Converts a top-left position into anchor + offsets, snapping to edges and centre lines. */
    private void place(ModConfig c, float x, float y, float w, float h) {
        float snap = 6;
        float cx = x + w / 2, cy = y + h / 2;
        snapX = Math.abs(cx - width / 2.0f) < snap;
        snapY = Math.abs(cy - height / 2.0f) < snap;
        if (snapX) x = (width - w) / 2;
        if (snapY) y = (height - h) / 2;
        if (x < snap) x = 4;
        if (y < snap) y = 4;
        if (x + w > width - snap) x = width - w - 4;
        if (y + h > height - snap) y = height - h - 4;
        int ax = snapX ? 1 : (cx < width / 3.0f ? 0 : (cx > width * 2 / 3.0f ? 2 : 1));
        int ay = snapY ? 1 : (cy < height / 3.0f ? 0 : (cy > height * 2 / 3.0f ? 2 : 1));
        if (ay == 1 && ax == 1) ay = cy < height / 2.0f ? 0 : 2;
        Anchor an = Anchor.TOP_RIGHT;
        for (Anchor a : Anchor.values()) if (a.ax == ax && a.ay == ay) an = a;
        c.hudAnchor = an;
        c.hudOffsetX = Math.round(ax == 0 ? x : (ax == 1 ? x - (width - w) / 2 : width - w - x));
        c.hudOffsetY = Math.round(ay == 0 ? y : (ay == 1 ? y - (height - h) / 2 : height - h - y));
        movedAt = Frame.now();
    }

    @Override
    protected void onClosing() {
        Sounds.close();
    }

    @Override
    protected long closeDurationMs() {
        return 0L;
    }

    @Override
    public void removed() {
        super.removed();
    }

    public boolean backToHub() {
        return backToHub;
    }

    @Override
    public void requestClose() {
        ModConfig.get().flush();
        if (backToHub) {
            Mc.openScreen(new HubScreen(3));
        } else {
            super.requestClose();
        }
    }
}
