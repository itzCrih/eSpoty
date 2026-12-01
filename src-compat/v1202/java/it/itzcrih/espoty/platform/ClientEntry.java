package it.itzcrih.espoty.platform;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import it.itzcrih.espoty.config.ModConfig;
import it.itzcrih.espoty.core.ESpoty;
import it.itzcrih.espoty.core.Playback;
import it.itzcrih.espoty.ui.screen.HudEditorScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import org.lwjgl.glfw.GLFW;

/** Fabric entry point for Minecraft 1.20.2-1.20.4. */
public final class ClientEntry implements ClientModInitializer {
    private static final String CATEGORY = "key.category.espoty";
    private static KeyMapping open, playPause, next, prev, toggleHud;

    static boolean isOpenKey(int key, int scan) {
        return open != null && open.matches(key, scan);
    }

    private static KeyMapping key(String name, int code) {
        return KeyBindingHelper.registerKeyBinding(new KeyMapping(name, code, CATEGORY));
    }

    @Override
    public void onInitializeClient() {
        open = key("key.espoty.open", GLFW.GLFW_KEY_K);
        playPause = key("key.espoty.play_pause", GLFW.GLFW_KEY_UNKNOWN);
        next = key("key.espoty.next", GLFW.GLFW_KEY_UNKNOWN);
        prev = key("key.espoty.prev", GLFW.GLFW_KEY_UNKNOWN);
        toggleHud = key("key.espoty.toggle_hud", GLFW.GLFW_KEY_UNKNOWN);

        ESpoty.init();

        HudRenderCallback.EVENT.register((g, delta) -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.options.hideGui) return;
            boolean chat = mc.screen instanceof ChatScreen;
            boolean editor = mc.screen instanceof McScreen && ((McScreen) mc.screen).ui instanceof HudEditorScreen;
            McGfx gfx = new McGfx(g);
            try {
                ESpoty.renderHud(gfx, g.guiWidth(), g.guiHeight(), chat, Mc.mouseX(), Mc.mouseY(), editor);
            } finally {
                gfx.finish();
            }
        });
        WorldRenderEvents.AFTER_ENTITIES.register(McWorld::render);

        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (screen instanceof ChatScreen) {
                ScreenMouseEvents.allowMouseClick(screen).register((s, x, y, b) -> !(b == 0 && ESpoty.hudClick(x, y)));
            } else if (screen instanceof TitleScreen) {
                ScreenEvents.afterRender(screen).register((s, g, mx, my, delta) -> {
                    McGfx gfx = new McGfx(g);
                    try {
                        ESpoty.renderMenu(gfx, w, h, Mc.mouseX(), Mc.mouseY());
                    } finally {
                        gfx.finish();
                    }
                });
                ScreenMouseEvents.allowMouseClick(screen).register((s, x, y, b) -> !(b == 0 && ESpoty.menuClick(x, y)));
            }
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            ESpoty.tick(client.player != null);
            ModConfig c = ModConfig.get();
            Playback.Track t = Playback.real();
            Mc.musicVolume(c.audioDuckingEnabled && t != null && t.playing ? c.duckingMultiplier : 1.0f);
            while (open.consumeClick()) ESpoty.openHub();
            while (playPause.consumeClick()) ESpoty.key(ESpoty.Key.PLAY_PAUSE);
            while (next.consumeClick()) ESpoty.key(ESpoty.Key.NEXT);
            while (prev.consumeClick()) ESpoty.key(ESpoty.Key.PREVIOUS);
            while (toggleHud.consumeClick()) ESpoty.key(ESpoty.Key.TOGGLE_HUD);
        });

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> {
            LiteralArgumentBuilder<FabricClientCommandSource> root = ClientCommandManager.literal("espoty")
                    .executes(ctx -> {
                        ESpoty.command("");
                        return 1;
                    });
            for (String sub : ESpoty.COMMANDS) {
                root.then(ClientCommandManager.literal(sub).executes(ctx -> {
                    ESpoty.command(sub);
                    return 1;
                }));
            }
            dispatcher.register(root);
        });

        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            Mc.musicVolume(1.0f);
            ESpoty.shutdown();
        });
    }
}
