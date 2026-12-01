package it.itzcrih.espoty.ui.screen.pages;

import it.itzcrih.espoty.config.ModConfig;
import it.itzcrih.espoty.platform.Mc;
import it.itzcrih.espoty.spotify.SpotifyAuth;
import it.itzcrih.espoty.spotify.SpotifyStateManager;
import it.itzcrih.espoty.ui.gfx.BaseGfx;
import it.itzcrih.espoty.ui.gfx.Col;
import it.itzcrih.espoty.ui.gfx.Draw;
import it.itzcrih.espoty.ui.gfx.Tex;
import it.itzcrih.espoty.ui.gfx.UiFont;
import it.itzcrih.espoty.ui.screen.HubScreen;
import it.itzcrih.espoty.ui.screen.Page;
import it.itzcrih.espoty.ui.theme.Theme;
import it.itzcrih.espoty.ui.widget.Ui;
import it.itzcrih.espoty.update.UpdateChecker;

/** Connection, audio, chat and general options. */
public final class SettingsPage implements Page {
    private String authStatus = "";

    public String name() { return "Settings"; }

    public String subtitle() { return "eSpoty " + UpdateChecker.getCurrentVersion() + " for Minecraft " + Mc.mcVersion(); }

    public Tex icon() { return Tex.I_TAB_SETTINGS; }

    public float draw(HubScreen hub, Ui ui, float x, float y, float w, float h) {
        ModConfig c = ModConfig.get();
        BaseGfx g = ui.g;

        // connection card
        boolean running = SpotifyStateManager.getInstance().isSpotifyRunning();
        boolean auth = SpotifyAuth.getInstance().isAuthenticated();
        float ch = 58;
        Draw.round(g, x, y, w, ch, 9, Col.a(Theme.surface, Theme.light ? 1 : 0.7f));
        Draw.roundH(g, x, y, w, ch, 9, Col.a(Theme.accent(), 0.14f), Col.a(Theme.accent(), 0));
        Draw.glow(g, x + 22, y + 22, 16, 16, Col.a(Theme.accent(), 0.4f));
        Draw.iconC(g, Tex.I_SPOTIFY, x + 22, y + 22, 18, Col.a(Theme.accent(), 1));
        Draw.text(g, "Spotify desktop app", x + 40, y + 11, 0.95f, Col.a(Theme.text, 1), UiFont.bold(), false);
        Draw.circle(g, x + 44, y + 27, 2.4f, Col.a(running ? 0x2BD46A : 0xE5484D, 1));
        Draw.textMid(g, running ? "Connected — works without logging in" : "Not detected — open Spotify on this PC", x + 50, y + 27, 0.76f, Col.a(Theme.textDim, 1), UiFont.regular(), false);
        Draw.circle(g, x + 44, y + 41, 2.4f, Col.a(auth ? 0x2BD46A : 0x8A909C, 1));
        String webLine = auth ? "Spotify account connected (Web API)" : (authStatus.isEmpty() ? "Account not connected (optional)" : authStatus);
        Draw.textMid(g, Draw.ellipsize(g, webLine, w - 150, 0.76f, UiFont.regular()), x + 50, y + 41, 0.76f, Col.a(Theme.textDim, 1), UiFont.regular(), false);
        if (auth) {
            if (ui.button("set.logout", x + w - 84, y + 20, 74, 18, "Disconnect", Ui.Style.SECONDARY)) SpotifyAuth.getInstance().logout();
        } else {
            if (ui.button("set.login", x + w - 84, y + 20, 74, 18, "Connect", Ui.Style.PRIMARY)) {
                SpotifyAuth.getInstance().startLoginFlow(s -> authStatus = s);
            }
        }

        Form f = new Form(ui, x, y + ch + 10, w);
        f.group("set.general", "General");
        c.enabled = f.toggle("set.hud", "Show the HUD", null, c.enabled);
        c.showChatFeedback = f.toggle("set.chat", "Chat messages", "Confirmations of keys and commands", c.showChatFeedback);
        c.mainMenuPlayer = f.toggle("set.menu", "Player on the title screen", null, c.mainMenuPlayer);
        f.group("set.audio", "Audio");
        c.audioDuckingEnabled = f.toggle("set.duck", "Lower game music while Spotify plays", null, c.audioDuckingEnabled);
        if (c.audioDuckingEnabled) {
            c.duckingMultiplier = f.sliderF("set.duckm", "Game music volume", c.duckingMultiplier * 100, 5, 100, 5, v -> Math.round(v) + "%") / 100f;
        }
        f.group("set.web", "Spotify Web API (optional)");
        float fy = f.y;
        Draw.textMid(g, "Custom client ID", x + 10, fy + 9, 0.92f, Col.a(Theme.text, 1), UiFont.regular(), false);
        String edited = ui.textField("set.cid", x + w - 10 - Math.min(170, w * 0.5f), fy + 2, Math.min(170, w * 0.5f), 15, c.customClientId, "Default eSpoty app");
        if (edited != null) {
            c.customClientId = edited.trim();
            c.markDirty();
        }
        f.space(Ui.ROW);
        f.group("set.misc", "Updates & privacy");
        c.checkForUpdates = f.toggle("set.upd", "Tell me about updates", null, c.checkForUpdates);
        c.metricsEnabled = f.toggle("set.metrics", "Anonymous usage statistics", "Helps the developer; no personal data", c.metricsEnabled);
        float end = f.end();
        float by = y + ch + 10 + end + 8;
        float bw = (w - 12) / 3;
        if (ui.button("set.reload", x, by, bw, 18, "Reconnect Spotify", Tex.I_REFRESH, Ui.Style.SECONDARY, true)) {
            SpotifyStateManager.getInstance().fullReload();
        }
        if (ui.button("set.gh", x + bw + 6, by, bw, 18, "Website", null, Ui.Style.SECONDARY, true)) {
            UpdateChecker.openWebpage("https://github.com/itzCrih/eSpoty");
        }
        if (ui.button("set.reset", x + 2 * (bw + 6), by, bw, 18, "Reset everything", null, Ui.Style.DANGER, true)) {
            for (String s : new String[]{"hud", "sky", "theme", "accent", "window", "backdrop", "cover", "uiFont", "animations", "uiSounds"}) c.resetSection(s);
        }
        Draw.text(g, "Keys: K opens eSpoty • Space play/pause • Tab next page • /espoty in chat", x, by + 26, 0.7f, Col.a(Theme.textMuted, 1), UiFont.regular(), false);
        return by + 36 - y;
    }
}
