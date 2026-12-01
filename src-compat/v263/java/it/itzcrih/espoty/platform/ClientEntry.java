package it.itzcrih.espoty.platform;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import it.itzcrih.espoty.config.ModConfig;
import it.itzcrih.espoty.core.ESpoty;
import it.itzcrih.espoty.core.Playback;
import it.itzcrih.espoty.ui.screen.HudEditorScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.resources.Identifier;
import com.mojang.blaze3d.platform.InputConstants;

/** Fabric entry point for Minecraft 26.x. */
public final class ClientEntry implements ClientModInitializer {
    private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("espoty", "main"));
    private static KeyMapping open, playPause, next, prev, toggleHud;

    static boolean isOpenKey(int key, int scan) {
        return open != null && open.matches(new KeyEvent(McScreen.lastRawKey, scan, 0));
    }

    private static KeyMapping key(String name, int code) {
        return KeyMappingHelper.registerKeyMapping(new KeyMapping(name, code, CATEGORY));
    }

    @Override
    public void onInitializeClient() {
        open = key("key.espoty.open", InputConstants.KEY_K);
        playPause = key("key.espoty.play_pause", InputConstants.UNKNOWN.getValue());
        next = key("key.espoty.next", InputConstants.UNKNOWN.getValue());
        prev = key("key.espoty.prev", InputConstants.UNKNOWN.getValue());
        toggleHud = key("key.espoty.toggle_hud", InputConstants.UNKNOWN.getValue());

        ESpoty.init();

        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("espoty", "hud"), (g, delta) -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.gui.hud.isHidden()) return;
            Screen cur = mc.gui.screen();
            boolean chat = cur instanceof ChatScreen;
            boolean editor = cur instanceof McScreen && ((McScreen) cur).ui instanceof HudEditorScreen;
            McGfx gfx = new McGfx(g);
            try {
                ESpoty.renderHud(gfx, g.guiWidth(), g.guiHeight(), chat, Mc.mouseX(), Mc.mouseY(), editor);
            } finally {
                gfx.finish();
            }
        });
        LevelRenderEvents.END_MAIN.register(McWorld::render);

        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (screen instanceof ChatScreen) {
                ScreenMouseEvents.allowMouseClick(screen).register((s, e) -> !(e.button() == 0 && ESpoty.hudClick(e.x(), e.y())));
            } else if (screen instanceof TitleScreen) {
                ScreenEvents.afterExtract(screen).register((s, g, mx, my, delta) -> {
                    McGfx gfx = new McGfx(g);
                    try {
                        ESpoty.renderMenu(gfx, w, h, Mc.mouseX(), Mc.mouseY());
                    } finally {
                        gfx.finish();
                    }
                });
                ScreenMouseEvents.allowMouseClick(screen).register((s, e) -> !(e.button() == 0 && ESpoty.menuClick(e.x(), e.y())));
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
            LiteralArgumentBuilder<FabricClientCommandSource> root = ClientCommands.literal("espoty")
                    .executes(ctx -> {
                        ESpoty.command("");
                        return 1;
                    });
            for (String sub : ESpoty.COMMANDS) {
                root.then(ClientCommands.literal(sub).executes(ctx -> {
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
