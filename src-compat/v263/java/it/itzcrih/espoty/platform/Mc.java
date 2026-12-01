package it.itzcrih.espoty.platform;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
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
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

import java.util.HashMap;
import java.util.Map;

/** Platform services for Minecraft 1.21.11. Every version family has a class with these same methods. */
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
            f.handle = f.isVanilla() ? Style.EMPTY : Style.EMPTY.withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath(f.namespace, f.path)));
        }
        return Component.literal(s).withStyle((Style) f.handle);
    }

    public static float width(String s, UiFont f) {
        if (s == null || s.isEmpty()) return 0;
        return mc().font.getSplitter().stringWidth(text(s, f));
    }

    // ------------------------------------------------------------------ textures

    static Identifier id(Tex t) {
        if (t.handle == null) t.handle = Identifier.parse(t.path);
        return (Identifier) t.handle;
    }

    /** Uploads ARGB pixels as a linear filtered texture (main thread). */
    public static Tex upload(String name, int w, int h, int[] argb) {
        NativeImage img = new NativeImage(w, h, false);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                img.setPixel(x, y, argb[y * w + x]);
            }
        }
        DynamicTexture tex = new DynamicTexture(() -> "espoty_" + name, img) {
            {
                this.sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
            }
        };
        Identifier id = Identifier.fromNamespaceAndPath("espoty", "dynamic/" + name);
        mc().getTextureManager().register(id, tex);
        Tex t = new Tex(id.toString(), w, h);
        t.handle = id;
        return t;
    }

    public static void release(Tex t) {
        if (t != null && t.handle != null) mc().getTextureManager().release((Identifier) t.handle);
    }

    // ------------------------------------------------------------------ misc

    public static void runOnMain(Runnable r) {
        mc().execute(r);
    }

    public static void playSound(String id, float pitch, float volume) {
        try {
            SoundEvent ev = SOUNDS.computeIfAbsent(id, k -> SoundEvent.createVariableRangeEvent(Identifier.parse(k)));
            mc().getSoundManager().play(SimpleSoundInstance.forUI(ev, pitch, volume));
        } catch (Throwable ignored) {
        }
    }

    public static String clipboard() {
        return mc().keyboardHandler.getClipboard();
    }

    public static void chat(String msg) {
        mc().execute(() -> mc().gui.hud.getChat().addClientSystemMessage(Component.literal(msg)));
    }

    public static void openScreen(UiScreen s) {
        Screen cur = mc().gui.screen();
        Object parent = cur instanceof McScreen ? ((McScreen) cur).parent : cur;
        mc().gui.setScreen(new McScreen(s, (Screen) parent));
    }

    public static void closeScreen(UiScreen s) {
        Screen cur = mc().gui.screen();
        if (cur instanceof McScreen && ((McScreen) cur).ui == s) {
            mc().gui.setScreen(((McScreen) cur).parent);
        }
    }

    public static boolean isOpenKey(int key, int scan) {
        return ClientEntry.isOpenKey(key, scan);
    }

    private static boolean ducked;

    /** Scales the game music volume (1 = normal). */
    public static void musicVolume(float k) {
        try {
            float base = (float) (double) mc().options.getSoundSourceOptionInstance(SoundSource.MUSIC).get();
            if (k >= 0.999f) {
                if (ducked) mc().getSoundManager().updateCategoryVolume(SoundSource.MUSIC, base);
                ducked = false;
            } else {
                mc().getSoundManager().updateCategoryVolume(SoundSource.MUSIC, base * k);
                ducked = true;
            }
        } catch (Throwable ignored) {
        }
    }
}
