package it.itzcrih.espoty.platform;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import org.joml.Matrix4f;
import it.itzcrih.espoty.ui.gfx.UiFont;
import it.itzcrih.espoty.ui.sky.SkyLyrics;
import it.itzcrih.espoty.ui.sky.World3D;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Sky lyrics in the 26.3 world renderer. */
public final class McWorld implements World3D {
    private static final McWorld INSTANCE = new McWorld();

    private PoseStack pose;
    private Camera camera;
    private Entity player;
    private float partial;
    private Font font;
    private SubmitNodeCollector out;

    public static void render(LevelRenderContext context) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.gui.hud.isHidden()) return;
        PoseStack ps = context.poseStack();
        if (ps == null) return;
        McWorld w = INSTANCE;
        w.pose = ps;
        w.camera = mc.gameRenderer.mainCamera();
        w.player = mc.player;
        w.partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        w.font = mc.font;
        w.out = context.submitNodeCollector();
        SkyLyrics.renderWorld(w);
    }

    public double camX() { return camera.position().x; }

    public double camY() { return camera.position().y; }

    public double camZ() { return camera.position().z; }

    public double eyeX() { return player.getEyePosition(partial).x; }

    public double eyeY() { return player.getEyePosition(partial).y; }

    public double eyeZ() { return player.getEyePosition(partial).z; }

    public float yaw() { return player.getViewYRot(partial); }

    public float pitch() { return player.getViewXRot(partial); }

    public float camYaw() { return camera.yRot(); }

    public float camPitch() { return camera.xRot(); }

    public double raycast(double x0, double y0, double z0, double x1, double y1, double z1) {
        Vec3 from = new Vec3(x0, y0, z0), to = new Vec3(x1, y1, z1);
        BlockHitResult hit = player.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (hit == null || hit.getType() == HitResult.Type.MISS) return -1;
        return hit.getLocation().distanceTo(from);
    }

    public void push() { pose.pushPose(); }

    public void pop() { pose.popPose(); }

    public void translate(double x, double y, double z) { pose.translate(x, y, z); }

    public void rotateY(float deg) { pose.mulPose(new Matrix4f().rotationY((float) Math.toRadians(deg))); }

    public void rotateX(float deg) { pose.mulPose(new Matrix4f().rotationX((float) Math.toRadians(deg))); }

    public void rotateZ(float deg) { pose.mulPose(new Matrix4f().rotationZ((float) Math.toRadians(deg))); }

    public void scale(float x, float y, float z) { pose.scale(x, y, z); }

    public void text(String s, float x, float y, int argb, UiFont f, boolean seeThrough) {
        if ((argb >>> 24) < 4) return;
        out.submitText(pose, x, y, Mc.text(s, f).getVisualOrderText(), false,
                seeThrough ? Font.DisplayMode.SEE_THROUGH : Font.DisplayMode.NORMAL, 0xF000F0, argb, 0, 0);
    }

    public float width(String s, UiFont f) {
        return Mc.width(s, f);
    }

    public void quad(float x0, float y0, int c0, float x1, float y1, int c1, float x2, float y2, int c2, float x3, float y3, int c3) {
        out.submitCustomGeometry(pose, RenderTypes.lightning(), (p, vc) -> {
            Matrix4f m = p.pose();
            vc.addVertex(m, x0, y0, 0).setColor(c0);
            vc.addVertex(m, x1, y1, 0).setColor(c1);
            vc.addVertex(m, x2, y2, 0).setColor(c2);
            vc.addVertex(m, x3, y3, 0).setColor(c3);
        });
    }
}
