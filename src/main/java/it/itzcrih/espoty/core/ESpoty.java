package it.itzcrih.espoty.core;

import it.itzcrih.espoty.ESpotyMod;
import it.itzcrih.espoty.config.ModConfig;
import it.itzcrih.espoty.platform.Mc;
import it.itzcrih.espoty.spotify.SpotifyProcessDetector;
import it.itzcrih.espoty.spotify.SpotifyStateManager;
import it.itzcrih.espoty.telemetry.TelemetryService;
import it.itzcrih.espoty.ui.anim.Frame;
import it.itzcrih.espoty.ui.gfx.BaseGfx;
import it.itzcrih.espoty.ui.hud.MediaHud;
import it.itzcrih.espoty.ui.screen.HubScreen;
import it.itzcrih.espoty.ui.sky.SkyLyrics;
import it.itzcrih.espoty.update.UpdateChecker;

/** Version independent glue called by every platform entry point. */
public final class ESpoty {
    private ESpoty() {}

    public static void init() {
        ModConfig.get();
        SpotifyStateManager.getInstance();
        UpdateChecker.getInstance().checkForUpdatesAsync();
        TelemetryService.getInstance();
        ESpotyMod.LOGGER.info("[eSpoty] Ready on Minecraft {}{}", Mc.mcVersion(), Playback.DEMO_FLAG ? " (demo mode)" : "");
    }

    /** End of every client tick. */
    public static void tick(boolean inGame) {
        ModConfig.get().tick();
        String notice = UpdateChecker.getInstance().pollChatNotice(inGame);
        if (notice != null) Mc.chat(notice);
        Playback.art();
    }

    /** Draws the in-game overlay (HUD + on-screen lyrics). */
    public static void renderHud(BaseGfx g, int w, int h, boolean chatOpen, float mouseX, float mouseY, boolean editorOpen) {
        Frame.begin();
        ModConfig c = ModConfig.get();
        if (!editorOpen) SkyLyrics.renderScreen(g, w, h);
        if (c.enabled && !editorOpen) {
            MediaHud.GAME.renderAnchored(g, w, h, mouseX, mouseY, chatOpen, false);
        }
    }

    public static boolean hudClick(double x, double y) {
        return ModConfig.get().enabled && MediaHud.GAME.click(x, y);
    }

    /** The now-playing card on the title screen. */
    public static void renderMenu(BaseGfx g, int w, int h, float mouseX, float mouseY) {
        if (!ModConfig.get().mainMenuPlayer) return;
        Frame.begin();
        if (Playback.current() == null) return;
        // fit in the space left of the centred Minecraft logo (~274 px wide) on small windows
        float cardW = MediaHud.MENU.size(ModConfig.get())[0];
        float room = w / 2.0f - 140 - 10;
        float k = Math.max(0.6f, Math.min(1.0f, room / cardW));
        MediaHud.MENU.render(g, 6, 6, k, mouseX, mouseY, true, false);
    }

    public static boolean menuClick(double x, double y) {
        return ModConfig.get().mainMenuPlayer && MediaHud.MENU.click(x, y);
    }

    public static void openHub() {
        Mc.openScreen(new HubScreen());
    }

    public enum Key { PLAY_PAUSE, NEXT, PREVIOUS, TOGGLE_HUD }

    public static void key(Key k) {
        switch (k) {
            case PLAY_PAUSE: Playback.togglePlay(); break;
            case NEXT: Playback.next(); break;
            case PREVIOUS: Playback.previous(); break;
            case TOGGLE_HUD: {
                ModConfig c = ModConfig.get();
                c.enabled = !c.enabled;
                c.markDirty();
                feedback("HUD " + (c.enabled ? "§aon" : "§coff"));
                break;
            }
        }
    }

    public static final String[] COMMANDS = {"play", "pause", "next", "prev", "now", "status", "refresh", "hud", "edit"};

    /** Runs /espoty &lt;sub&gt;. */
    public static void command(String sub) {
        SpotifyStateManager sm = SpotifyStateManager.getInstance();
        switch (sub) {
            case "play": sm.play(); feedback("Playback resumed."); break;
            case "pause": sm.pause(); feedback("Playback paused."); break;
            case "next": Playback.next(); feedback("Skipped to the next track."); break;
            case "prev": Playback.previous(); feedback("Back to the previous track."); break;
            case "now": {
                Playback.Track t = Playback.current();
                feedback(t != null ? "Now playing: §f" + t.title + " §7by §f" + t.artist : "Nothing is playing.");
                break;
            }
            case "status": {
                boolean pc = SpotifyProcessDetector.isSpotifyRunning();
                Playback.Track t = Playback.current();
                feedback("Spotify app: " + (pc ? "§arunning" : "§cclosed") + "§7, track: §f" + (t != null ? t.title : "none"));
                break;
            }
            case "refresh": sm.fullReload(); feedback("Spotify connection reloaded."); break;
            case "hud": key(Key.TOGGLE_HUD); break;
            case "edit": Mc.runOnMain(() -> Mc.openScreen(new it.itzcrih.espoty.ui.screen.HudEditorScreen(false))); break;
            default: Mc.runOnMain(ESpoty::openHub); break;
        }
    }

    public static void feedback(String msg) {
        if (ModConfig.get().showChatFeedback) Mc.chat("§a♫ §7eSpoty §8» §7" + msg);
    }

    public static void shutdown() {
        ModConfig.get().flush();
        SpotifyStateManager.getInstance().shutdown();
    }
}
