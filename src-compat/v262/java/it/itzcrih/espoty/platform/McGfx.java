package it.itzcrih.espoty.platform;

import it.itzcrih.espoty.ui.gfx.BaseGfx;
import it.itzcrih.espoty.ui.gfx.Tex;
import it.itzcrih.espoty.ui.gfx.UiFont;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import org.joml.Matrix3x2fStack;

/** {@link BaseGfx} on top of 26.x's GuiGraphicsExtractor (Matrix3x2f pose, deferred GUI rendering). */
public final class McGfx extends BaseGfx {
    private final GuiGraphicsExtractor g;
    private final Matrix3x2fStack pose;
    private final Font font;

    public McGfx(GuiGraphicsExtractor g) {
        this.g = g;
        this.pose = g.pose();
        this.font = Minecraft.getInstance().font;
    }

    @Override
    protected void pushImpl() {
        pose.pushMatrix();
    }

    @Override
    protected void popImpl() {
        pose.popMatrix();
    }

    @Override
    protected void translateImpl(float x, float y) {
        pose.translate(x, y);
    }

    @Override
    protected void scaleImpl(float x, float y) {
        pose.scale(x, y);
    }

    @Override
    protected void rotateImpl(float radians) {
        pose.rotate(radians);
    }

    @Override
    public void fill(float x, float y, float w, float h, int argb) {
        argb = am(argb);
        if ((argb >>> 24) == 0 || w <= 0 || h <= 0) return;
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(w, h);
        g.fill(0, 0, 1, 1, argb);
        pose.popMatrix();
    }

    @Override
    public void gradientV(float x, float y, float w, float h, int top, int bottom) {
        top = am(top);
        bottom = am(bottom);
        if (((top | bottom) >>> 24) == 0 || w <= 0 || h <= 0) return;
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(w / 64.0f, h / 64.0f);
        g.fillGradient(0, 0, 64, 64, top, bottom);
        pose.popMatrix();
    }

    @Override
    public void blit(Tex tex, float x, float y, float w, float h, float u0, float v0, float u1, float v1, int argb) {
        argb = am(argb);
        if ((argb >>> 24) == 0 || w <= 0 || h <= 0) return;
        int ru = Math.round(u1 - u0), rv = Math.round(v1 - v0);
        int aw = Math.max(1, Math.abs(ru)), ah = Math.max(1, Math.abs(rv));
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(w / aw, h / ah);
        g.blit(RenderPipelines.GUI_TEXTURED, Mc.id(tex), 0, 0, u0, v0, aw, ah, ru, rv, tex.width, tex.height, argb);
        pose.popMatrix();
    }

    @Override
    public void text(String s, float x, float y, int argb, UiFont f, boolean shadow) {
        argb = am(argb);
        if ((argb >>> 24) < 8 || s == null || s.isEmpty()) return;
        Component c = Mc.text(s, f);
        if (x != 0 || y != 0) {
            pose.pushMatrix();
            pose.translate(x, y);
            g.text(font, c, 0, 0, argb, shadow);
            pose.popMatrix();
        } else {
            g.text(font, c, 0, 0, argb, shadow);
        }
    }

    @Override
    public float width(String s, UiFont f) {
        return Mc.width(s, f);
    }

    @Override
    protected void applyScissor(int x0, int y0, int x1, int y1) {
        pose.pushMatrix();
        pose.identity();
        g.enableScissor(x0, y0, x1, y1);
        pose.popMatrix();
    }

    @Override
    protected void clearScissor() {
        g.disableScissor();
    }

    @Override
    public void layer() {
        g.nextStratum();
    }
}
