package it.itzcrih.espoty.platform;

import it.itzcrih.espoty.ui.screen.UiScreen;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Minecraft screen hosting a version independent {@link UiScreen}. */
public final class McScreen extends Screen {
    /** Raw (SDL) code of the key being handled, for keybinding matches. */
    static int lastRawKey;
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
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        if (minecraft == null || minecraft.level == null) super.extractBackground(g, mouseX, mouseY, delta);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        McGfx gfx = new McGfx(g);
        try {
            ui.renderFrame(gfx, Mc.mouseX(), Mc.mouseY());
        } finally {
            gfx.finish();
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean doubleClick) {
        return ui.mouseClicked(e.x(), e.y(), e.button());
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent e) {
        return ui.mouseReleased(e.x(), e.y(), e.button());
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
        return ui.mouseDragged(e.x(), e.y(), e.button(), dx, dy);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double h, double v) {
        return ui.mouseScrolled(x, y, v);
    }

    @Override
    public boolean keyPressed(KeyEvent e) {
        lastRawKey = e.key();
        int mods = (e.hasShiftDown() ? 1 : 0) | (e.hasControlDown() ? 2 : 0) | (e.hasAltDown() ? 4 : 0);
        if (ui.keyPressed(glfwKey(e.key()), e.keycode(), mods)) return true;
        return super.keyPressed(e);
    }

    @Override
    public boolean charTyped(CharacterEvent e) {
        String s = e.codepointAsString();
        boolean used = false;
        for (int i = 0; i < s.length(); i++) used |= ui.charTyped(s.charAt(i), 0);
        return used;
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

    /** 26.3 reports SDL key codes; the shared UI works with the classic GLFW numbers. */
    private static int glfwKey(int k) {
        if (k == InputConstants.KEY_ESCAPE) return 256;
        if (k == InputConstants.KEY_RETURN) return 257;
        if (k == InputConstants.KEY_TAB) return 258;
        if (k == InputConstants.KEY_BACKSPACE) return 259;
        if (k == InputConstants.KEY_DELETE) return 261;
        if (k == InputConstants.KEY_RIGHT) return 262;
        if (k == InputConstants.KEY_LEFT) return 263;
        if (k == InputConstants.KEY_HOME) return 268;
        if (k == InputConstants.KEY_END) return 269;
        if (k == InputConstants.KEY_NUMPADENTER) return 335;
        if (k == InputConstants.KEY_SPACE) return 32;
        if (k == InputConstants.KEY_A) return 65;
        if (k == InputConstants.KEY_C) return 67;
        if (k == InputConstants.KEY_V) return 86;
        return -1000 - k; // anything else: never matches a GLFW constant
    }
}
