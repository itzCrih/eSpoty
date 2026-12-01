package it.itzcrih.espoty.ui.screen;

import it.itzcrih.espoty.config.ModConfig;
import it.itzcrih.espoty.platform.Mc;
import it.itzcrih.espoty.ui.anim.Frame;
import it.itzcrih.espoty.ui.gfx.BaseGfx;
import it.itzcrih.espoty.ui.theme.Theme;
import it.itzcrih.espoty.ui.widget.Ui;

/**
 * A full screen written against {@link BaseGfx}. The platform wraps it in a Minecraft Screen
 * ({@code McScreen}) that forwards drawing and input.
 */
public abstract class UiScreen {
    public final Ui ui = new Ui();
    public int width, height;
    /** The Minecraft screen to return to (opaque, owned by the platform layer). */
    public Object parent;
    protected boolean closing;
    private long closeAt;

    public void init(int w, int h) {
        this.width = w;
        this.height = h;
    }

    public final void renderFrame(BaseGfx g, float mouseX, float mouseY) {
        Frame.begin();
        Theme.update();
        ui.begin(g, mouseX, mouseY);
        render(g, mouseX, mouseY);
        ui.end();
        if (closing && System.currentTimeMillis() - closeAt > closeDurationMs()) {
            closing = false;
            ModConfig.get().flush();
            Mc.closeScreen(this);
        }
    }

    protected abstract void render(BaseGfx g, float mouseX, float mouseY);

    /** 0..1 progress of the closing animation (1 = fully closed). */
    protected float closingProgress() {
        if (!closing) return 0;
        return Math.min(1, (System.currentTimeMillis() - closeAt) / (float) Math.max(1, closeDurationMs()));
    }

    protected long closeDurationMs() {
        return ModConfig.get().animations ? 140L : 0L;
    }

    /** Starts the closing animation; the screen is closed when it ends. */
    public void requestClose() {
        if (closing) return;
        closing = true;
        closeAt = System.currentTimeMillis();
        onClosing();
    }

    protected void onClosing() {}

    public void tick() {}

    public void removed() {
        ModConfig.get().flush();
    }

    // ------------------------------------------------------------------ input (forwarded by McScreen)

    public boolean mouseClicked(double x, double y, int button) {
        ui.onClick(x, y, button);
        return true;
    }

    public boolean mouseReleased(double x, double y, int button) {
        ui.onRelease(button);
        return true;
    }

    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        return true;
    }

    public boolean mouseScrolled(double x, double y, double amount) {
        ui.onScroll(amount);
        return true;
    }

    public boolean keyPressed(int key, int scan, int mods) {
        if (ui.onKey(key, mods)) {
            if (key == 256) ui.unfocus();
            return true;
        }
        if (key == 256) { // escape
            if (ui.popupOpen()) {
                ui.closePopup();
                return true;
            }
            requestClose();
            return true;
        }
        return false;
    }

    public boolean charTyped(char c, int mods) {
        ui.onChar(c);
        return ui.hasFocus();
    }

    public boolean pausesGame() {
        return false;
    }
}
