package it.itzcrih.espoty.platform;

import it.itzcrih.espoty.ui.gfx.BaseGfx;
import it.itzcrih.espoty.ui.gfx.Tex;
import it.itzcrih.espoty.ui.gfx.UiFont;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.network.chat.Component;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

/** {@link BaseGfx} on top of 1.20.2-1.20.4's GuiGraphics (Matrix3x2f pose, deferred GUI rendering). */
public final class McGfx extends BaseGfx {
    private final GuiGraphics g;
    private final PoseStack pose;
    private final Font font;

    public McGfx(GuiGraphics g) {
        this.g = g;
        this.pose = g.pose();
        this.font = Minecraft.getInstance().font;
    }

    @Override
    protected void pushImpl() {
        pose.pushPose();
    }

    @Override
    protected void popImpl() {
        pose.popPose();
    }

    @Override
    protected void translateImpl(float x, float y) {
        pose.translate(x, y, 0);
    }

    @Override
    protected void scaleImpl(float x, float y) {
        pose.scale(x, y, 1);
    }

    @Override
    protected void rotateImpl(float radians) {
        pose.mulPose(Axis.ZP.rotation(radians));
    }

    @Override
    public void fill(float x, float y, float w, float h, int argb) {
        argb = am(argb);
        if ((argb >>> 24) == 0 || w <= 0 || h <= 0) return;
        pose.pushPose();
        pose.translate(x, y, 0);
        pose.scale(w, h, 1);
        g.fill(0, 0, 1, 1, argb);
        pose.popPose();
    }

    @Override
    public void gradientV(float x, float y, float w, float h, int top, int bottom) {
        top = am(top);
        bottom = am(bottom);
        if (((top | bottom) >>> 24) == 0 || w <= 0 || h <= 0) return;
        pose.pushPose();
        pose.translate(x, y, 0);
        pose.scale(w / 64.0f, h / 64.0f, 1);
        g.fillGradient(0, 0, 64, 64, top, bottom);
        pose.popPose();
    }

    @Override
    public void blit(Tex tex, float x, float y, float w, float h, float u0, float v0, float u1, float v1, int argb) {
        argb = am(argb);
        if ((argb >>> 24) == 0 || w <= 0 || h <= 0) return;
        int ru = Math.round(u1 - u0), rv = Math.round(v1 - v0);
        int aw = Math.max(1, Math.abs(ru)), ah = Math.max(1, Math.abs(rv));
        pose.pushPose();
        pose.translate(x, y, 0);
        pose.scale(w / aw, h / ah, 1);
        g.setColor(((argb >> 16) & 255) / 255f, ((argb >> 8) & 255) / 255f, (argb & 255) / 255f, (argb >>> 24) / 255f);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.blit(Mc.id(tex), 0, 0, aw, ah, u0, v0, ru, rv, tex.width, tex.height);
        g.setColor(1, 1, 1, 1);
        pose.popPose();
    }

    @Override
    public void text(String s, float x, float y, int argb, UiFont f, boolean shadow) {
        argb = am(argb);
        if ((argb >>> 24) < 8 || s == null || s.isEmpty()) return;
        Component c = Mc.text(s, f);
        if (x != 0 || y != 0) {
            pose.pushPose();
            pose.translate(x, y, 0);
            g.drawString(font, c, 0, 0, argb, shadow);
            pose.popPose();
        } else {
            g.drawString(font, c, 0, 0, argb, shadow);
        }
    }

    @Override
    public float width(String s, UiFont f) {
        return Mc.width(s, f);
    }

    @Override
    protected void applyScissor(int x0, int y0, int x1, int y1) {
        pose.pushPose();
        pose.setIdentity();
        g.enableScissor(x0, y0, x1, y1);
        pose.popPose();
    }

    @Override
    protected void clearScissor() {
        g.disableScissor();
    }

    @Override
    public void layer() {
        g.flush();
    }
}
