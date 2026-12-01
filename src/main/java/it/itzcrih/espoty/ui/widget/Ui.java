package it.itzcrih.espoty.ui.widget;

import it.itzcrih.espoty.config.ModConfig;
import it.itzcrih.espoty.platform.Mc;
import it.itzcrih.espoty.ui.anim.Anim;
import it.itzcrih.espoty.ui.anim.Ease;
import it.itzcrih.espoty.ui.anim.Frame;
import it.itzcrih.espoty.ui.gfx.BaseGfx;
import it.itzcrih.espoty.ui.gfx.Col;
import it.itzcrih.espoty.ui.gfx.Draw;
import it.itzcrih.espoty.ui.gfx.Tex;
import it.itzcrih.espoty.ui.gfx.UiFont;
import it.itzcrih.espoty.ui.theme.Theme;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Immediate-mode widget toolkit: widgets are drawn and handle their input in the same call, keep
 * their animation state by id, and return the (possibly changed) value. Input events from the
 * screen are queued and consumed by the first widget under the cursor during the next frame.
 */
public final class Ui {
    public BaseGfx g;
    public float mx = -1000, my = -1000;
    private boolean down;

    // queued input
    private float clickX, clickY;
    private int clickButton = -1;
    private final java.util.ArrayDeque<float[]> pendingClicks = new java.util.ArrayDeque<>();
    private boolean clickTaken;
    private boolean released;
    private float wheel;
    private final StringBuilder typed = new StringBuilder();
    private final List<int[]> keys = new ArrayList<>();

    // widget state
    private String active;   // widget being dragged
    private String focus;    // text field with the keyboard
    private String hot, lastHot;
    private boolean hotSound;
    private boolean inPopupDraw;
    private final Map<String, Anim> anims = new HashMap<>();
    private final Map<String, Object> state = new HashMap<>();

    // popup (drawn on top, gets the click first)
    private String popupId;
    private float[] popupRect;
    private Runnable popupDraw;
    private String popupOwnerThisFrame;
    private boolean clickInPopup;

    private String tooltip;
    private long tooltipSince;
    private String tooltipKey;

    // ------------------------------------------------------------------ frame

    public void begin(BaseGfx g, float mouseX, float mouseY) {
        this.g = g;
        float[] pc = pendingClicks.poll();
        if (pc != null) {
            clickX = pc[0];
            clickY = pc[1];
            clickButton = (int) pc[2];
            clickTaken = false;
        }
        this.mx = mouseX;
        this.my = mouseY;
        this.hot = null;
        this.hotSound = false;
        this.popupDraw = null;
        this.popupOwnerThisFrame = null;
        this.tooltip = null;
        this.clickInPopup = clickButton >= 0 && popupId != null && popupRect != null
                && clickX >= popupRect[0] && clickX < popupRect[2] && clickY >= popupRect[1] && clickY < popupRect[3];
        if (clickButton >= 0 && popupId != null && !clickInPopup) {
            // a click outside an open popup closes it and does nothing else
            closePopup();
            clickTaken = true;
        }
    }

    public void end() {
        if (popupId != null && popupOwnerThisFrame == null) {
            closePopup();
        }
        if (popupDraw != null) {
            g.layer();
            inPopupDraw = true;
            try {
                popupDraw.run();
            } finally {
                inPopupDraw = false;
            }
        }
        if (tooltip != null) {
            if (!tooltip.equals(tooltipKey)) {
                tooltipKey = tooltip;
                tooltipSince = Frame.now();
            }
            if (Frame.now() - tooltipSince > 450L) {
                g.layer();
                drawTooltip(tooltip);
            }
        } else {
            tooltipKey = null;
        }
        if (hot != null && hotSound && !hot.equals(lastHot)) {
            Sounds.hover();
        }
        lastHot = hot;
        clickButton = -1;
        clickTaken = false;
        released = false;
        wheel = 0;
        typed.setLength(0);
        keys.clear();
    }

    // ------------------------------------------------------------------ input from the screen

    public void onClick(double x, double y, int button) {
        if (pendingClicks.size() < 8) pendingClicks.add(new float[]{(float) x, (float) y, button});
        down = button == 0;
        if (focus != null) focus = null; // a field that is clicked again takes the focus back
    }

    public void onRelease(int button) {
        if (button == 0) {
            down = false;
            released = true;
        }
    }

    public void onScroll(double amount) {
        wheel += (float) amount;
    }

    public void onChar(char c) {
        if (focus != null) typed.append(c);
    }

    /** Returns true when a focused text field takes the key. */
    public boolean onKey(int key, int mods) {
        if (focus != null) {
            keys.add(new int[]{key, mods});
            return true;
        }
        return false;
    }

    public boolean hasFocus() {
        return focus != null;
    }

    public void unfocus() {
        focus = null;
    }

    public boolean dragging() {
        return active != null;
    }

    public boolean popupOpen() {
        return popupId != null;
    }

    public void closePopup() {
        popupId = null;
        popupRect = null;
    }

    /** Scroll wheel amount this frame if the mouse is inside the rectangle (and consumes it). */
    public float wheel(float x, float y, float w, float h) {
        if (wheel != 0 && over(x, y, w, h) && !clickInPopupArea()) {
            float v = wheel;
            wheel = 0;
            return v;
        }
        return 0;
    }

    private boolean clickInPopupArea() {
        return popupId != null && popupRect != null && mx >= popupRect[0] && mx < popupRect[2] && my >= popupRect[1] && my < popupRect[3];
    }

    // ------------------------------------------------------------------ hit testing

    public float lmx() {
        return g.localX(mx);
    }

    public float lmy() {
        return g.localY(my);
    }

    /** Mouse over a local rectangle (respecting the clip, and not over an open popup). */
    public boolean over(float x, float y, float w, float h) {
        if (!g.inClip(mx, my)) return false;
        if (!inPopupDraw && popupId != null && clickInPopupArea()) return false;
        float lx = lmx(), ly = lmy();
        return lx >= x && lx < x + w && ly >= y && ly < y + h;
    }

    /** Whether a queued left click landed in the rectangle; consumes it. */
    public boolean clicked(float x, float y, float w, float h) {
        if (clickButton != 0 || clickTaken || clickInPopup) return false;
        if (!g.inClip(clickX, clickY)) return false;
        float lx = g.localX(clickX), ly = g.localY(clickY);
        if (lx >= x && lx < x + w && ly >= y && ly < y + h) {
            clickTaken = true;
            return true;
        }
        return false;
    }

    /** Like clicked() but for widgets drawn inside the popup layer. */
    private boolean clickedInPopup(float x, float y, float w, float h) {
        if (clickButton != 0 || clickTaken || !clickInPopup) return false;
        float lx = g.localX(clickX), ly = g.localY(clickY);
        if (lx >= x && lx < x + w && ly >= y && ly < y + h) {
            clickTaken = true;
            return true;
        }
        return false;
    }

    private boolean overPopupItem(float x, float y, float w, float h) {
        float lx = lmx(), ly = lmy();
        return lx >= x && lx < x + w && ly >= y && ly < y + h;
    }

    public boolean mouseDown() {
        return down;
    }

    public void hot(String id) {
        hot = id;
    }

    public Anim anim(String id, float initial, float speed) {
        Anim a = anims.get(id);
        if (a == null) {
            a = new Anim(initial, speed);
            anims.put(id, a);
        }
        return a;
    }

    public Anim anim(String id) {
        return anim(id, 0, 14f);
    }

    @SuppressWarnings("unchecked")
    public <T> T state(String id, T def) {
        Object o = state.get(id);
        if (o == null) {
            state.put(id, def);
            return def;
        }
        return (T) o;
    }

    public void setState(String id, Object v) {
        state.put(id, v);
    }

    public void tooltip(String text) {
        tooltip = text;
    }

    private void drawTooltip(String text) {
        float size = 0.8f;
        UiFont f = UiFont.regular();
        float w = Draw.width(g, text, size, f) + 12, h = 15;
        float x = g.localX(mx) + 8, y = g.localY(my) + 12;
        float sw = g.localX(Mc.guiWidth()), sh = g.localY(Mc.guiHeight());
        if (x + w > sw - 4) x = sw - 4 - w;
        if (y + h > sh - 4) y = g.localY(my) - h - 4;
        Draw.shadow(g, x, y, w, h, 6, 0.35f);
        Draw.round(g, x, y, w, h, 5, Col.a(Theme.surface2, 0.98f));
        Draw.outline(g, x, y, w, h, 5, 0.6f, Col.a(Theme.border, 0.9f));
        Draw.textMid(g, text, x + 6, y + h / 2, size, Col.a(Theme.text, 1), f, false);
    }

    // ------------------------------------------------------------------ text helpers

    public UiFont font() {
        return UiFont.regular();
    }

    public UiFont bold() {
        return UiFont.bold();
    }

    public void label(String s, float x, float cy, float size, int rgb, float alpha) {
        Draw.textMid(g, s, x, cy, size, Col.a(rgb, alpha), font(), false);
    }

    public void header(String s, float x, float y, float w) {
        Draw.text(g, s.toUpperCase(), x, y, 0.72f, Col.a(Theme.textMuted, 1), UiFont.UI_BOLD, false);
    }

    // ------------------------------------------------------------------ buttons

    public enum Style { PRIMARY, SECONDARY, GHOST, DANGER }

    public boolean button(String id, float x, float y, float w, float h, String text, Style style) {
        return button(id, x, y, w, h, text, null, style, true);
    }

    public boolean button(String id, float x, float y, float w, float h, String text, Tex icon, Style style, boolean enabled) {
        boolean hov = enabled && over(x, y, w, h);
        if (hov) {
            hot(id);
            hotSound = true;
        }
        float hv = anim(id + "#h").to(hov);
        boolean pressed = hov && down;
        float pr = anim(id + "#p", 0, 30f).to(pressed);
        float s = 1.0f - 0.04f * pr;
        g.push();
        g.translate(x + w / 2, y + h / 2);
        g.scale(s, s);
        g.translate(-w / 2, -h / 2);
        float r = Math.min(7, h / 2);
        int fg;
        float ea = enabled ? 1.0f : 0.45f;
        switch (style) {
            case PRIMARY: {
                int base = Theme.accent();
                Draw.round(g, 0, 0, w, h, r, Col.a(Col.mixRgb(base | 0xFF000000, 0xFFFFFFFF, 0.12f * hv), ea));
                if (hv > 0.01f) Draw.glow(g, w / 2, h / 2, w * 0.7f, h * 1.4f, Col.a(base, 0.18f * hv));
                fg = Col.onColor(base);
                break;
            }
            case DANGER: {
                int base = 0xE5484D;
                Draw.round(g, 0, 0, w, h, r, Col.a(base, (0.16f + 0.2f * hv) * ea));
                fg = Col.lighten(base, 0.35f);
                break;
            }
            case GHOST:
                Draw.round(g, 0, 0, w, h, r, Col.a(Theme.light ? 0x000000 : 0xFFFFFF, 0.06f * hv));
                fg = Col.mixRgb(Theme.textDim | 0xFF000000, Theme.text | 0xFF000000, hv) & 0xFFFFFF;
                break;
            default:
                Draw.round(g, 0, 0, w, h, r, Col.a(Col.mixRgb(Theme.surface2 | 0xFF000000, Theme.surfaceHover | 0xFF000000, hv), ea));
                Draw.outline(g, 0, 0, w, h, r, 0.6f, Col.a(Theme.border, 0.8f));
                fg = Theme.text;
                break;
        }
        UiFont f = UiFont.bold();
        float size = h >= 20 ? 0.92f : 0.82f;
        float tw = text == null ? 0 : Draw.width(g, text, size, f);
        float iw = icon != null ? h * 0.5f : 0;
        float gap = icon != null && tw > 0 ? 5 : 0;
        float sx = (w - tw - iw - gap) / 2;
        if (icon != null) Draw.icon(g, icon, sx, (h - iw) / 2, iw, Col.a(fg, ea));
        if (text != null) Draw.textMid(g, text, sx + iw + gap, h / 2, size, Col.a(fg, ea), f, false);
        g.pop();
        if (enabled && clicked(x, y, w, h)) {
            Sounds.click();
            return true;
        }
        return false;
    }

    /** Round icon button; {@code on} lights it with the accent colour. */
    public boolean iconButton(String id, float cx, float cy, float size, Tex icon, boolean on, boolean enabled, String tip) {
        float hit = size + 8;
        boolean hov = enabled && over(cx - hit / 2, cy - hit / 2, hit, hit);
        if (hov) {
            hot(id);
            hotSound = true;
            if (tip != null) tooltip(tip);
        }
        float hv = anim(id + "#h").to(hov);
        float pr = anim(id + "#p", 0, 30f).to(hov && down);
        float bg = Math.max(hv * 0.08f, 0);
        if (bg > 0.003f) Draw.circle(g, cx, cy, hit / 2, Col.a(Theme.light ? 0x000000 : 0xFFFFFF, bg));
        int col = on ? Theme.accent() : Col.mixRgb(Theme.textDim | 0xFF000000, Theme.text | 0xFF000000, hv) & 0xFFFFFF;
        float s = size * (1.0f + 0.08f * hv - 0.1f * pr);
        Draw.iconC(g, icon, cx, cy, s, Col.a(col, enabled ? 1.0f : 0.35f));
        if (on) Draw.circle(g, cx, cy + size / 2 + 3.5f, 1.2f, Col.a(Theme.accent(), 1));
        if (enabled && clicked(cx - hit / 2, cy - hit / 2, hit, hit)) {
            Sounds.click();
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ setting rows

    public static final float ROW = 26;

    private void rowLabel(String label, String desc, float x, float y, float h, float hv) {
        int c = Col.mixRgb(Theme.text | 0xFF000000, 0xFFFFFFFF, Theme.light ? 0 : hv * 0.3f) & 0xFFFFFF;
        if (desc == null) {
            Draw.textMid(g, label, x, y + h / 2, 0.92f, Col.a(c, 1), font(), false);
        } else {
            Draw.textMid(g, label, x, y + h / 2 - 4.5f, 0.92f, Col.a(c, 1), font(), false);
            Draw.textMid(g, desc, x, y + h / 2 + 5.5f, 0.72f, Col.a(Theme.textMuted, 1), font(), false);
        }
    }

    private void rowHover(String id, float x, float y, float w, float h) {
        float hv = anim(id + "#row").to(over(x - 6, y, w + 12, h));
        if (hv > 0.01f) Draw.round(g, x - 6, y + 1, w + 12, h - 2, 6, Col.a(Theme.light ? 0x000000 : 0xFFFFFF, 0.035f * hv));
    }

    public boolean toggle(String id, float x, float y, float w, String label, String desc, boolean value) {
        float h = desc == null ? ROW : ROW + 6;
        rowHover(id, x, y, w, h);
        boolean hov = over(x - 6, y, w + 12, h);
        if (hov) hot(id);
        rowLabel(label, desc, x, y, h, anim(id + "#h").to(hov));
        float sw = 24, sh = 13;
        float sx = x + w - sw, sy = y + (h - sh) / 2;
        float t = anim(id + "#v", value ? 1 : 0, 16f).to(value);
        float e = Ease.outBack(t);
        int off = Theme.light ? 0xD5D8DF : 0x3A3E49;
        Draw.round(g, sx, sy, sw, sh, sh / 2, Col.a(Col.mixRgb(off | 0xFF000000, Theme.accent() | 0xFF000000, t), 1));
        if (t > 0.01f) Draw.glow(g, sx + sw / 2, sy + sh / 2, sw * 0.9f, sh * 1.4f, Col.a(Theme.accent(), 0.12f * t));
        float kr = sh / 2 - 1.8f;
        float kx = sx + sh / 2 + (sw - sh) * e;
        float press = anim(id + "#p", 0, 26f).to(hov && down);
        Draw.shadow(g, kx - kr, sy + sh / 2 - kr, kr * 2, kr * 2, 2, 0.25f);
        g.push();
        g.translate(kx, sy + sh / 2);
        g.scale(1 + 0.25f * press, 1);
        Draw.circle(g, 0, 0, kr, 0xFFFFFFFF);
        g.pop();
        if (clicked(x - 6, y, w + 12, h)) {
            Sounds.toggle(!value);
            return !value;
        }
        return value;
    }

    public interface Fmt {
        String f(float v);
    }

    public float slider(String id, float x, float y, float w, String label, float value, float min, float max, float step, Fmt fmt) {
        float h = ROW + 6;
        rowHover(id, x, y, w, h);
        float trackY = y + h - 8;
        boolean hovRow = over(x - 6, y, w + 12, h);
        if (hovRow) hot(id);
        Draw.textMid(g, label, x, y + 9, 0.92f, Col.a(Theme.text, 1), font(), false);
        float p = (Math.max(min, Math.min(max, value)) - min) / (max - min);
        float pa = anim(id + "#pos", p, 22f).to(p);
        if (clicked(x - 4, trackY - 6, w + 8, 12)) {
            active = id;
        }
        boolean drag = id.equals(active);
        if (drag) {
            if (!down) {
                active = null;
            } else {
                float np = Math.max(0, Math.min(1, (lmx() - x) / w));
                float nv = min + np * (max - min);
                if (step > 0) nv = Math.round(nv / step) * step;
                nv = Math.max(min, Math.min(max, nv));
                if (nv != value) {
                    value = nv;
                    if (step > 0 && ((max - min) / step) <= 40) Sounds.play("scroll", 1.0f + np * 0.4f, 0.12f);
                }
            }
        }
        String vs = fmt.f(value);
        Draw.textRight(g, vs, x + w, y + 9, 0.85f, Col.a(drag ? Theme.accent() : Theme.textDim, 1), UiFont.UI_SEMIBOLD, false);
        float hv = anim(id + "#kh").to(drag || over(x - 4, trackY - 6, w + 8, 12));
        float th = 3 + hv;
        int trackC = Theme.light ? 0xD9DCE3 : 0x30343E;
        Draw.round(g, x, trackY - th / 2, w, th, th / 2, Col.a(trackC, 1));
        Draw.roundH(g, x, trackY - th / 2, Math.max(th, w * pa), th, th / 2, Col.a(Theme.accent2(), 1), Col.a(Theme.accent(), 1));
        float kx = x + w * pa;
        float kr = 4f + 1.2f * hv;
        if (hv > 0.01f) Draw.glow(g, kx, trackY, kr * 3, kr * 3, Col.a(Theme.accent(), 0.3f * hv));
        Draw.shadow(g, kx - kr, trackY - kr, kr * 2, kr * 2, 2, 0.3f);
        Draw.circle(g, kx, trackY, kr, 0xFFFFFFFF);
        return value;
    }

    public int sliderInt(String id, float x, float y, float w, String label, int value, int min, int max, String suffix) {
        return Math.round(slider(id, x, y, w, label, value, min, max, 1, v -> Math.round(v) + suffix));
    }

    /** Dropdown on the right side of a row. */
    public <E extends Enum<E> & ModConfig.Labeled> E choice(String id, float x, float y, float w, String label, String desc, E value, E[] values) {
        float h = desc == null ? ROW : ROW + 6;
        rowHover(id, x, y, w, h);
        boolean rowHov = over(x - 6, y, w + 12, h);
        rowLabel(label, desc, x, y, h, anim(id + "#h").to(rowHov));
        float bw = Math.min(130, w * 0.48f), bh = 17;
        float bx = x + w - bw, by = y + (h - bh) / 2;
        boolean hov = over(bx, by, bw, bh);
        if (hov) hot(id);
        boolean open = id.equals(popupId);
        float hv = anim(id + "#bh").to(hov || open);
        Draw.round(g, bx, by, bw, bh, 5, Col.a(Col.mixRgb(Theme.surface2 | 0xFF000000, Theme.surfaceHover | 0xFF000000, hv), 1));
        Draw.outline(g, bx, by, bw, bh, 5, 0.6f, Col.a(open ? Theme.accent() : Theme.border, open ? 0.9f : 0.8f));
        String vs = Draw.ellipsize(g, value.label(), bw - 24, 0.85f, font());
        Draw.textMid(g, vs, bx + 7, by + bh / 2, 0.85f, Col.a(Theme.text, 1), font(), false);
        float oa = anim(id + "#open", 0, 16f).to(open);
        g.push();
        g.translate(bx + bw - 10, by + bh / 2);
        g.rotate((float) Math.PI * oa);
        Draw.iconC(g, Tex.I_CHEVRON, 0, 0, 7, Col.a(Theme.textDim, 1));
        g.pop();
        if (clicked(bx, by, bw, bh) || (!open && clicked(x - 6, y, w + 12, h))) {
            Sounds.click();
            if (open) {
                closePopup();
            } else {
                popupId = id;
                state.put(id + "#openedAt", Frame.now());
            }
            open = id.equals(popupId);
        }
        E result = value;
        if (open) {
            popupOwnerThisFrame = id;
            final float px = bx, pw = bw;
            float itemH = 16;
            float ph = values.length * itemH + 6;
            float sh = g.localY(Mc.guiHeight());
            boolean up = by + bh + 4 + ph > sh - 6;
            final float py = up ? by - 4 - ph : by + bh + 4;
            popupRect = new float[]{g.absX(px), g.absY(py), g.absX(px + pw), g.absY(py + ph)};
            final Object[] chosen = new Object[1];
            // remember the transform so the popup is drawn at the same place in the top layer
            final float[] snap = g.snapshot();
            popupDraw = () -> {
                g.push();
                g.restore(snap);
                float k = Ease.outCubic(anim(id + "#pop", 0, 18f).to(1));
                g.push();
                g.translate(px + pw / 2, up ? py + ph : py);
                g.scale(1, 0.85f + 0.15f * k);
                g.translate(-(px + pw / 2), -(up ? py + ph : py));
                Draw.shadow(g, px, py, pw, ph, 8, 0.45f * k);
                Draw.round(g, px, py, pw, ph, 6, Col.a(Theme.surface2, k));
                Draw.outline(g, px, py, pw, ph, 6, 0.6f, Col.a(Theme.border, k));
                for (int i = 0; i < values.length; i++) {
                    float iy = py + 3 + i * itemH;
                    boolean ih = overPopupItem(px + 3, iy, pw - 6, itemH);
                    float ihv = anim(id + "#i" + i).to(ih);
                    boolean sel = values[i] == value;
                    if (ihv > 0.01f) Draw.round(g, px + 3, iy, pw - 6, itemH, 4, Col.a(Theme.accent(), 0.16f * ihv * k));
                    int tc = sel ? Theme.accent() : Theme.text;
                    Draw.textMid(g, values[i].label(), px + 9 + 2 * ihv, iy + itemH / 2, 0.85f, Col.a(tc, k), UiFont.regular(), false);
                    if (sel) Draw.iconC(g, Tex.I_CHECK, px + pw - 11, iy + itemH / 2, 7, Col.a(Theme.accent(), k));
                    if (clickedInPopup(px + 3, iy, pw - 6, itemH)) {
                        chosen[0] = values[i];
                    }
                }
                g.pop();
                g.pop();
            };
            Object pick = state.remove(id + "#pick");
            if (pick != null) {
                result = values[(Integer) pick];
            }
            // the click inside the popup is resolved after drawing it: store it for the next frame
            final E[] vals = values;
            Runnable inner = popupDraw;
            popupDraw = () -> {
                inner.run();
                if (chosen[0] != null) {
                    for (int i = 0; i < vals.length; i++) {
                        if (vals[i] == chosen[0]) state.put(id + "#pick", i);
                    }
                    Sounds.click();
                    closePopup();
                }
            };
        } else {
            anim(id + "#pop", 0, 18f).snap(0);
            Object pick = state.remove(id + "#pick");
            if (pick != null) result = values[(Integer) pick];
        }
        return result;
    }

    /** Segmented control (for 2-4 short options). */
    public <E extends Enum<E> & ModConfig.Labeled> E segmented(String id, float x, float y, float w, float h, E value, E[] values) {
        Draw.round(g, x, y, w, h, Math.min(7, h / 2), Col.a(Theme.light ? 0xE4E6EC : 0x101216, 1));
        float sw = w / values.length;
        int idx = value.ordinal();
        for (int i = 0; i < values.length; i++) if (values[i] == value) idx = i;
        float pos = anim(id + "#sel", idx, 16f).to(idx);
        Draw.shadow(g, x + 2 + pos * sw, y + 2, sw - 4, h - 4, 3, 0.25f);
        Draw.round(g, x + 2 + pos * sw, y + 2, sw - 4, h - 4, Math.min(6, (h - 4) / 2), Col.a(Theme.light ? 0xFFFFFF : Theme.surfaceHover, 1));
        E result = value;
        for (int i = 0; i < values.length; i++) {
            float ix = x + i * sw;
            boolean hov = over(ix, y, sw, h);
            if (hov) hot(id + i);
            float hv = anim(id + "#h" + i).to(hov);
            boolean sel = values[i] == value;
            int c = sel ? Theme.text : (Col.mixRgb(Theme.textMuted | 0xFF000000, Theme.text | 0xFF000000, hv) & 0xFFFFFF);
            String l = Draw.ellipsize(g, values[i].label(), sw - 6, 0.82f, UiFont.UI_SEMIBOLD);
            Draw.textCentered(g, l, ix + sw / 2, y + h / 2, 0.82f, Col.a(c, 1), UiFont.UI_SEMIBOLD, false);
            if (clicked(ix, y, sw, h) && !sel) {
                Sounds.tab();
                result = values[i];
            }
        }
        return result;
    }

    // ------------------------------------------------------------------ colours

    public static final int[] SWATCHES = {
            0x1ED760, 0x2DD4BF, 0x38BDF8, 0x6366F1, 0xA855F7, 0xEC4899,
            0xF43F5E, 0xF97316, 0xFACC15, 0xFFFFFF, 0x9CA3AF, 0x111111,
    };

    /** Colour row: a swatch that opens a picker with presets, a saturation/brightness square, hue bar and hex field. */
    public int color(String id, float x, float y, float w, String label, String desc, int rgb) {
        float h = desc == null ? ROW : ROW + 6;
        rowHover(id, x, y, w, h);
        boolean rowHov = over(x - 6, y, w + 12, h);
        rowLabel(label, desc, x, y, h, anim(id + "#h").to(rowHov));
        float sw = 30, sh = 14;
        float sx = x + w - sw, sy = y + (h - sh) / 2;
        boolean hov = over(sx - 54, sy, sw + 54, sh);
        if (hov) hot(id);
        boolean open = id.equals(popupId);
        Draw.textRight(g, Col.hex(rgb), sx - 6, sy + sh / 2, 0.78f, Col.a(Theme.textMuted, 1), UiFont.regular(), false);
        Draw.round(g, sx, sy, sw, sh, sh / 2, Col.a(rgb, 1));
        Draw.outline(g, sx, sy, sw, sh, sh / 2, 0.8f, Col.a(open ? Theme.accent() : (Theme.light ? 0x000000 : 0xFFFFFF), open ? 1 : 0.18f));
        if (clicked(sx - 54, sy, sw + 54, sh) || (!open && clicked(x - 6, y, w + 12, h))) {
            Sounds.click();
            if (open) closePopup();
            else {
                popupId = id;
                float[] hsv = java.awt.Color.RGBtoHSB((rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255, null);
                state.put(id + "#hsv", hsv);
            }
            open = id.equals(popupId);
        }
        int result = rgb;
        Object pick = state.remove(id + "#pick");
        if (pick != null) result = (Integer) pick;
        if (!open) {
            anim(id + "#pop", 0, 18f).snap(0);
            return result;
        }
        popupOwnerThisFrame = id;
        final float pw = 150, ph = 150;
        float scrW = g.localX(Mc.guiWidth()), scrH = g.localY(Mc.guiHeight());
        float px0 = Math.min(sx + sw - pw, scrW - pw - 6);
        float py0 = sy + sh + 5;
        if (py0 + ph > scrH - 6) py0 = sy - 5 - ph;
        final float px = px0, py = py0;
        popupRect = new float[]{g.absX(px), g.absY(py), g.absX(px + pw), g.absY(py + ph)};
        final float[] snap = g.snapshot();
        final int cur = result;
        popupDraw = () -> {
            g.push();
            g.restore(snap);
            float k = Ease.outCubic(anim(id + "#pop", 0, 18f).to(1));
            float[] hsv = state(id + "#hsv", java.awt.Color.RGBtoHSB((cur >> 16) & 255, (cur >> 8) & 255, cur & 255, null));
            Draw.shadow(g, px, py, pw, ph, 10, 0.5f * k);
            Draw.round(g, px, py, pw, ph, 8, Col.a(Theme.surface2, k));
            Draw.outline(g, px, py, pw, ph, 8, 0.6f, Col.a(Theme.border, k));
            // saturation / brightness square
            float qx = px + 8, qy = py + 8, qw = pw - 16, qh = 64;
            int cols = 48;
            for (int i = 0; i < cols; i++) {
                float s = i / (float) (cols - 1);
                int top = Col.hsv(hsv[0], s, 1.0f);
                g.gradientV(qx + i * qw / cols, qy, qw / cols + 0.05f, qh, Col.a(top, k), Col.a(0x000000, k));
            }
            float cx = qx + hsv[1] * qw, cy = qy + (1 - hsv[2]) * qh;
            Draw.ring(g, cx, cy, 3.5f, Col.a(0xFFFFFF, k));
            int newRgb = -1;
            String dragId = id + "#sq";
            if (clickedInPopup(qx, qy, qw, qh)) active = dragId;
            if (dragId.equals(active)) {
                if (!down) active = null;
                else {
                    hsv[1] = Math.max(0, Math.min(1, (lmx() - qx) / qw));
                    hsv[2] = 1 - Math.max(0, Math.min(1, (lmy() - qy) / qh));
                    newRgb = Col.hsv(hsv[0], hsv[1], hsv[2]);
                }
            }
            // hue bar
            float hy = qy + qh + 6, hh = 7;
            int segs = 36;
            for (int i = 0; i < segs; i++) {
                g.fill(qx + i * qw / segs, hy, qw / segs + 0.05f, hh, Col.a(Col.hsv(i / (float) segs, 1, 1), k));
            }
            Draw.circle(g, qx + hsv[0] * qw, hy + hh / 2, 4, Col.a(0xFFFFFF, k));
            Draw.circle(g, qx + hsv[0] * qw, hy + hh / 2, 2.8f, Col.a(Col.hsv(hsv[0], 1, 1), k));
            String hueId = id + "#hue";
            if (clickedInPopup(qx - 3, hy - 3, qw + 6, hh + 6)) active = hueId;
            if (hueId.equals(active)) {
                if (!down) active = null;
                else {
                    hsv[0] = Math.max(0, Math.min(0.999f, (lmx() - qx) / qw));
                    newRgb = Col.hsv(hsv[0], hsv[1], hsv[2]);
                }
            }
            // presets
            float sy2 = hy + hh + 7;
            float sd = (qw - 5 * 4) / 6;
            for (int i = 0; i < SWATCHES.length; i++) {
                float ix = qx + (i % 6) * (sd + 4), iy = sy2 + (i / 6) * 11;
                boolean ih = overPopupItem(ix, iy, sd, 9);
                Draw.round(g, ix, iy, sd, 9, 4.5f, Col.a(SWATCHES[i], k));
                if (ih || SWATCHES[i] == cur) Draw.outline(g, ix - 1, iy - 1, sd + 2, 11, 5.5f, 0.8f, Col.a(Theme.text, k * (ih ? 0.9f : 0.6f)));
                if (clickedInPopup(ix, iy, sd, 9)) {
                    newRgb = SWATCHES[i];
                    float[] n = java.awt.Color.RGBtoHSB((newRgb >> 16) & 255, (newRgb >> 8) & 255, newRgb & 255, null);
                    hsv[0] = n[0]; hsv[1] = n[1]; hsv[2] = n[2];
                }
            }
            // hex field
            float fy = sy2 + 25;
            String hexId = id + "#hex";
            String txt = textFieldRaw(hexId, qx, fy, qw, 14, focus != null && focus.equals(hexId) ? null : Col.hex(newRgb >= 0 ? newRgb : cur), true);
            if (txt != null) {
                int parsed = Col.parseHex(txt);
                if (parsed >= 0) {
                    newRgb = parsed;
                    float[] n = java.awt.Color.RGBtoHSB((parsed >> 16) & 255, (parsed >> 8) & 255, parsed & 255, null);
                    hsv[0] = n[0]; hsv[1] = n[1]; hsv[2] = n[2];
                }
            }
            if (newRgb >= 0) state.put(id + "#pick", newRgb);
            g.pop();
        };
        return result;
    }

    // ------------------------------------------------------------------ text fields

    /** Single line text field. Returns the edited text when it changed this frame, otherwise null. */
    public String textField(String id, float x, float y, float w, float h, String value, String placeholder) {
        String v = state(id + "#text", value == null ? "" : value);
        if (!id.equals(focus) && value != null && !value.equals(v)) {
            v = value;
            state.put(id + "#text", v);
        }
        return field(id, x, y, w, h, v, placeholder, false);
    }

    /** Field used inside popups (clicks come from the popup layer). */
    private String textFieldRaw(String id, float x, float y, float w, float h, String display, boolean inPopup) {
        String v = state(id + "#text", display == null ? "" : display);
        if (display != null && !id.equals(focus)) {
            v = display;
            state.put(id + "#text", v);
        }
        return field(id, x, y, w, h, v, "", inPopup);
    }

    private String field(String id, float x, float y, float w, float h, String v, String placeholder, boolean inPopup) {
        boolean hov = inPopup ? overPopupItem(x, y, w, h) : over(x, y, w, h);
        if (hov) hot(id);
        boolean clickedNow = inPopup ? clickedInPopup(x, y, w, h) : clicked(x, y, w, h);
        if (clickedNow) {
            focus = id;
            state.put(id + "#caret", v.length());
        }
        boolean f = id.equals(focus);
        float fa = anim(id + "#f").to(f);
        Draw.round(g, x, y, w, h, 5, Col.a(Theme.light ? 0xFFFFFF : 0x0E1014, 1));
        Draw.outline(g, x, y, w, h, 5, 0.7f, Col.a(Col.mixRgb(Theme.border | 0xFF000000, Theme.accent() | 0xFF000000, fa), 1));
        String changed = null;
        int caret = state(id + "#caret", v.length());
        caret = Math.max(0, Math.min(v.length(), caret));
        if (f) {
            StringBuilder sb = new StringBuilder(v);
            for (int i = 0; i < typed.length(); i++) {
                char c = typed.charAt(i);
                if (c >= 32 && c != 127) {
                    sb.insert(caret, c);
                    caret++;
                    Sounds.type();
                }
            }
            for (int[] k : keys) {
                int key = k[0];
                boolean ctrl = (k[1] & 2) != 0;
                if (key == 259 && caret > 0) { // backspace
                    sb.deleteCharAt(caret - 1);
                    caret--;
                } else if (key == 261 && caret < sb.length()) { // delete
                    sb.deleteCharAt(caret);
                } else if (key == 263) {
                    caret = Math.max(0, caret - 1);
                } else if (key == 262) {
                    caret = Math.min(sb.length(), caret + 1);
                } else if (key == 268) {
                    caret = 0;
                } else if (key == 269) {
                    caret = sb.length();
                } else if (ctrl && key == 86) { // paste
                    String clip = Mc.clipboard();
                    if (clip != null) {
                        clip = clip.replace("\n", "").replace("\r", "");
                        sb.insert(caret, clip);
                        caret += clip.length();
                    }
                } else if (ctrl && key == 65) {
                    sb.setLength(0);
                    caret = 0;
                } else if (key == 257 || key == 335 || key == 256) { // enter / escape
                    focus = null;
                }
            }
            if (!sb.toString().equals(v)) {
                v = sb.toString();
                changed = v;
                state.put(id + "#text", v);
            }
            state.put(id + "#caret", caret);
        }
        float size = Math.min(0.85f, (h - 4) / 10.5f);
        UiFont font = font();
        g.scissor(x + 3, y, w - 6, h);
        if (v.isEmpty() && !f) {
            Draw.textMid(g, placeholder, x + 6, y + h / 2, size, Col.a(Theme.textMuted, 1), font, false);
        } else {
            float cw = Draw.width(g, v.substring(0, caret), size, font);
            float off = Math.max(0, cw - (w - 14));
            Draw.textMid(g, v, x + 6 - off, y + h / 2, size, Col.a(Theme.text, 1), font, false);
            if (f && (Frame.now() / 530L) % 2L == 0L) {
                g.fill(x + 6 - off + cw, y + 3, 0.8f, h - 6, Col.a(Theme.accent(), 1));
            }
        }
        g.endScissor();
        return changed;
    }

    // ------------------------------------------------------------------ scroll areas

    /** Smooth scrolling: returns the eased offset for an area whose content is contentH tall. */
    public float scroll(String id, float x, float y, float w, float h, float contentH) {
        float max = Math.max(0, contentH - h);
        float target = state(id + "#scroll", 0f);
        float wh = wheel(x, y, w, h);
        if (wh != 0) {
            target -= wh * 34;
        }
        target = Math.max(0, Math.min(max, target));
        state.put(id + "#scroll", target);
        Anim a = anim(id + "#scrollA", target, 16f);
        float v = a.to(target);
        // scrollbar
        if (max > 0) {
            float hv = anim(id + "#sbh").to(over(x, y, w, h));
            float bh = Math.max(18, h * h / contentH);
            float by = y + (h - bh) * (v / max);
            Draw.round(g, x + w - 3.5f, by, 2.5f, bh, 1.25f, Col.a(Theme.light ? 0x000000 : 0xFFFFFF, 0.08f + 0.14f * hv));
        }
        return v;
    }

    public void scrollTo(String id, float offset) {
        state.put(id + "#scroll", Math.max(0, offset));
    }

    public float scrollTarget(String id) {
        return state(id + "#scroll", 0f);
    }

    public void consume(Consumer<Ui> c) {
        c.accept(this);
    }

    public static <T> String fmt(Function<T, String> f, T v) {
        return f.apply(v);
    }
}
