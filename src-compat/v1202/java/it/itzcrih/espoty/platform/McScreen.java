package it.itzcrih.espoty.platform;

import it.itzcrih.espoty.ui.screen.UiScreen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Minecraft screen hosting a version independent {@link UiScreen}. */
public final class McScreen extends Screen {
    public final UiScreen ui;
    public final Screen parent;

    public McScreen(UiScreen ui, Screen parent) {
        super(Component.literal("eSpoty"));
        this.ui = ui;
        this.parent = parent;
        ui.parent = parent;
    }

    @Override
    protected void init() {
        ui.init(width, height);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
        if (minecraft == null || minecraft.level == null) super.renderBackground(g, mouseX, mouseY, delta);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        // the hotbar, hearts and HUD sit at a raised GUI depth: lift the hub above them
        g.pose().pushPose();
        g.pose().translate(0, 0, 400);
        McGfx gfx = new McGfx(g);
        try {
            ui.renderFrame(gfx, Mc.mouseX(), Mc.mouseY());
        } finally {
            gfx.finish();
            g.pose().popPose();
        }
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        return ui.mouseClicked(x, y, button);
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        return ui.mouseReleased(x, y, button);
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        return ui.mouseDragged(x, y, button, dx, dy);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double h, double v) {
        return ui.mouseScrolled(x, y, v);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (ui.keyPressed(key, scan, mods)) return true;
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean charTyped(char c, int mods) {
        return ui.charTyped(c, mods);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public void onClose() {
        ui.requestClose();
    }

    @Override
    public void tick() {
        ui.tick();
    }

    @Override
    public void removed() {
        ui.removed();
    }

    @Override
    public boolean isPauseScreen() {
        return ui.pausesGame();
    }
}
