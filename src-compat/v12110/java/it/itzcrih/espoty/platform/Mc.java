package it.itzcrih.espoty.platform;

import com.mojang.blaze3d.platform.NativeImage;
import it.itzcrih.espoty.ui.gfx.Tex;
import it.itzcrih.espoty.ui.gfx.UiFont;
import it.itzcrih.espoty.ui.screen.UiScreen;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

import java.util.HashMap;
import java.util.Map;

/** Platform services for Minecraft 1.21.10. Every version family has a class with these same methods. */
public final class Mc {
    private Mc() {}

    private static final Map<String, SoundEvent> SOUNDS = new HashMap<>();

    public static Minecraft mc() {
        return Minecraft.getInstance();
    }

    public static String mcVersion() {
        return FabricLoader.getInstance().getModContainer("minecraft")
                .map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("?");
    }

    public static int guiWidth() {
        return mc().getWindow().getGuiScaledWidth();
    }

    public static int guiHeight() {
        return mc().getWindow().getGuiScaledHeight();
    }

    /** Mouse position in GUI coordinates, with sub-pixel precision. */
    public static float mouseX() {
        return (float) (mc().mouseHandler.xpos() * guiWidth() / Math.max(1, mc().getWindow().getScreenWidth()));
    }

    public static float mouseY() {
        return (float) (mc().mouseHandler.ypos() * guiHeight() / Math.max(1, mc().getWindow().getScreenHeight()));
    }

    // ------------------------------------------------------------------ text

    static Component text(String s, UiFont f) {
        if (f.handle == null) {
            f.handle = f.isVanilla() ? Style.EMPTY : Style.EMPTY.withFont(new FontDescription.Resource(ResourceLocation.fromNamespaceAndPath(f.namespace, f.path)));
        }
        return Component.literal(s).withStyle((Style) f.handle);
    }

    public static float width(String s, UiFont f) {
        if (s == null || s.isEmpty()) return 0;
        return mc().font.getSplitter().stringWidth(text(s, f));
    }

    // ------------------------------------------------------------------ textures

    static ResourceLocation id(Tex t) {
        if (t.handle == null) t.handle = ResourceLocation.parse(t.path);
        return (ResourceLocation) t.handle;
    }

    /** Uploads ARGB pixels as a linear filtered texture (main thread). */
    public static Tex upload(String name, int w, int h, int[] argb) {
        NativeImage img = new NativeImage(w, h, false);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                img.setPixel(x, y, argb[y * w + x]);
            }
        }
        DynamicTexture tex = new DynamicTexture(() -> "espoty_" + name, img);
        tex.setFilter(true, false);
        tex.setClamp(true);
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("espoty", "dynamic/" + name);
        mc().getTextureManager().register(id, tex);
        Tex t = new Tex(id.toString(), w, h);
        t.handle = id;
        return t;
    }

    public static void release(Tex t) {
        if (t != null && t.handle != null) mc().getTextureManager().release((ResourceLocation) t.handle);
    }

    // ------------------------------------------------------------------ misc

    public static void runOnMain(Runnable r) {
        mc().execute(r);
    }

    public static void playSound(String id, float pitch, float volume) {
        try {
            SoundEvent ev = SOUNDS.computeIfAbsent(id, k -> SoundEvent.createVariableRangeEvent(ResourceLocation.parse(k)));
            mc().getSoundManager().play(SimpleSoundInstance.forUI(ev, pitch, volume));
        } catch (Throwable ignored) {
        }
    }

    public static String clipboard() {
        return mc().keyboardHandler.getClipboard();
    }

    public static void chat(String msg) {
        mc().execute(() -> mc().gui.getChat().addMessage(Component.literal(msg)));
    }

    public static void openScreen(UiScreen s) {
        Screen cur = mc().screen;
        Object parent = cur instanceof McScreen ? ((McScreen) cur).parent : cur;
        mc().setScreen(new McScreen(s, (Screen) parent));
    }

    public static void closeScreen(UiScreen s) {
        Screen cur = mc().screen;
        if (cur instanceof McScreen && ((McScreen) cur).ui == s) {
            mc().setScreen(((McScreen) cur).parent);
        }
    }

    public static boolean isOpenKey(int key, int scan) {
        return ClientEntry.isOpenKey(key, scan);
    }

    private static boolean ducked;

    /** Lowers the game music while Spotify plays (1 = normal). */
    public static void musicVolume(float k) {
        // this version has no per-category volume override: while ducked, game music simply stays off
        try {
            if (k < 0.999f) {
                mc().getMusicManager().stopPlaying();
                ducked = true;
            } else {
                ducked = false;
            }
        } catch (Throwable ignored) {
        }
    }
}
