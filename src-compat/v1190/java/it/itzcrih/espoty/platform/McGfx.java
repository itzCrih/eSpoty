package it.itzcrih.espoty.platform;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector3f;
import it.itzcrih.espoty.ui.gfx.BaseGfx;
import it.itzcrih.espoty.ui.gfx.Tex;
import it.itzcrih.espoty.ui.gfx.UiFont;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;

/** {@link BaseGfx} for 1.19.x: immediate rendering through a PoseStack and GuiComponent helpers. */
public final class McGfx extends BaseGfx {
    private final PoseStack pose;
    private final Font font;

    public McGfx(PoseStack pose) {
        this.pose = pose;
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
        pose.mulPose(Vector3f.ZP.rotation(radians));
    }

    @Override
    public void fill(float x, float y, float w, float h, int argb) {
        argb = am(argb);
        if ((argb >>> 24) == 0 || w <= 0 || h <= 0) return;
        pose.pushPose();
        pose.translate(x, y, 0);
        pose.scale(w, h, 1);
        GuiComponent.fill(pose, 0, 0, 1, 1, argb);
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
        Grad.grad(pose, 0, 0, 64, 64, top, bottom);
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
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, Mc.id(tex));
        RenderSystem.setShaderColor(((argb >> 16) & 255) / 255f, ((argb >> 8) & 255) / 255f, (argb & 255) / 255f, (argb >>> 24) / 255f);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        GuiComponent.blit(pose, 0, 0, aw, ah, u0, v0, ru, rv, tex.width, tex.height);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        pose.popPose();
    }

    @Override
    public void text(String s, float x, float y, int argb, UiFont f, boolean shadow) {
        argb = am(argb);
        if ((argb >>> 24) < 8 || s == null || s.isEmpty()) return;
        Component c = Mc.text(s, f);
        RenderSystem.enableBlend();
        if (shadow) font.drawShadow(pose, c, x, y, argb);
        else font.draw(pose, c, x, y, argb);
    }

    @Override
    public float width(String s, UiFont f) {
        return Mc.width(s, f);
    }

    @Override
    protected void applyScissor(int x0, int y0, int x1, int y1) {
        Minecraft mc = Minecraft.getInstance();
        double k = mc.getWindow().getGuiScale();
        int wh = mc.getWindow().getHeight();
        RenderSystem.enableScissor((int) (x0 * k), (int) (wh - y1 * k), Math.max(0, (int) ((x1 - x0) * k)), Math.max(0, (int) ((y1 - y0) * k)));
    }

    @Override
    protected void clearScissor() {
        RenderSystem.disableScissor();
    }

    @Override
    public void layer() {
        pose.translate(0, 0, 50);
    }

    /** fillGradient is protected in 1.19.x. */
    private static final class Grad extends GuiComponent {
        private static final Grad I = new Grad();

        static void grad(PoseStack p, int x0, int y0, int x1, int y1, int a, int b) {
            I.fillGradient(p, x0, y0, x1, y1, a, b);
        }
    }
}
