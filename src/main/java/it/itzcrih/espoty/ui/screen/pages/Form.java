package it.itzcrih.espoty.ui.screen.pages;

import it.itzcrih.espoty.config.ModConfig;
import it.itzcrih.espoty.ui.gfx.Col;
import it.itzcrih.espoty.ui.gfx.Draw;
import it.itzcrih.espoty.ui.theme.Theme;
import it.itzcrih.espoty.ui.widget.Ui;

/**
 * Lays settings out as cards of rows. A card's background uses the height measured the frame before,
 * so cards can be drawn behind rows whose count changes (rows that appear only when an option is on).
 */
final class Form {
    final Ui ui;
    final float x, w;
    float y;
    private final float y0;
    private String group;
    private float groupY;
    private final ModConfig c = ModConfig.get();

    Form(Ui ui, float x, float y, float w) {
        this.ui = ui;
        this.x = x;
        this.y = y;
        this.y0 = y;
        this.w = w;
    }

    void group(String id, String title) {
        close();
        if (y > y0) y += 8;
        ui.header(title, x + 2, y, w);
        y += 11;
        group = id;
        groupY = y;
        float hgt = ui.state("form#" + id, 0f);
        if (hgt > 0) {
            Draw.round(ui.g, x, y, w, hgt, 8, Col.a(Theme.surface, Theme.light ? 1f : 0.7f));
            Draw.outline(ui.g, x, y, w, hgt, 8, 0.6f, Col.a(Theme.light ? 0x000000 : 0xFFFFFF, Theme.light ? 0.06f : 0.04f));
        }
        y += 4;
    }

    private void close() {
        if (group != null) {
            y += 4;
            ui.setState("form#" + group, y - groupY);
            group = null;
        }
    }

    float end() {
        close();
        return y - y0;
    }

    private float ix() {
        return x + 10;
    }

    private float iw() {
        return w - 20;
    }

    boolean toggle(String id, String label, String desc, boolean v) {
        boolean r = ui.toggle(id, ix(), y, iw(), label, desc, v);
        y += desc == null ? Ui.ROW : Ui.ROW + 6;
        if (r != v) c.markDirty();
        return r;
    }

    int slider(String id, String label, int v, int min, int max, String suffix) {
        int r = ui.sliderInt(id, ix(), y, iw(), label, v, min, max, suffix);
        y += Ui.ROW + 6;
        if (r != v) c.markDirty();
        return r;
    }

    float sliderF(String id, String label, float v, float min, float max, float step, Ui.Fmt f) {
        float r = ui.slider(id, ix(), y, iw(), label, v, min, max, step, f);
        y += Ui.ROW + 6;
        if (r != v) c.markDirty();
        return r;
    }

    <E extends Enum<E> & ModConfig.Labeled> E choice(String id, String label, String desc, E v, E[] values) {
        E r = ui.choice(id, ix(), y, iw(), label, desc, v, values);
        y += desc == null ? Ui.ROW : Ui.ROW + 6;
        if (r != v) c.markDirty();
        return r;
    }

    <E extends Enum<E> & ModConfig.Labeled> E segmented(String id, E v, E[] values) {
        E r = ui.segmented(id, ix(), y + 3, iw(), 18, v, values);
        y += 25;
        if (r != v) c.markDirty();
        return r;
    }

    int color(String id, String label, String desc, int v) {
        int r = ui.color(id, ix(), y, iw(), label, desc, v);
        y += desc == null ? Ui.ROW : Ui.ROW + 6;
        if (r != v) c.markDirty();
        return r;
    }

    void space(float h) {
        y += h;
    }
}
