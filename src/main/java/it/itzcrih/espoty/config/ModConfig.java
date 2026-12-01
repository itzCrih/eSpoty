package it.itzcrih.espoty.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import it.itzcrih.espoty.ESpotyMod;
import net.fabricmc.loader.api.FabricLoader;

import java.io.File;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Every option of the mod. Plain public fields (the UI binds to them directly), saved as JSON in
 * config/espoty/config.json. Changes made while dragging sliders are written lazily by {@link #tick()}.
 */
public class ModConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final File FILE = FabricLoader.getInstance().getConfigDir().resolve("espoty/config.json").toFile();
    private static ModConfig INSTANCE;

    // ------------------------------------------------------------------ enums

    public interface Labeled {
        String label();
    }

    public enum HudStyle implements Labeled {
        CARD("Card"), COMPACT("Compact"), ISLAND("Island"), LARGE("Large");
        private final String l; HudStyle(String l) { this.l = l; } public String label() { return l; }
    }

    public enum Anchor implements Labeled {
        TOP_LEFT("Top left", 0, 0), TOP_CENTER("Top center", 1, 0), TOP_RIGHT("Top right", 2, 0),
        MIDDLE_LEFT("Middle left", 0, 1), MIDDLE_RIGHT("Middle right", 2, 1),
        BOTTOM_LEFT("Bottom left", 0, 2), BOTTOM_CENTER("Bottom center", 1, 2), BOTTOM_RIGHT("Bottom right", 2, 2);
        private final String l; public final int ax, ay;
        Anchor(String l, int ax, int ay) { this.l = l; this.ax = ax; this.ay = ay; }
        public String label() { return l; }
    }

    public enum ProgressStyle implements Labeled {
        BAR("Bar"), LINE("Thin line"), WAVE("Wave");
        private final String l; ProgressStyle(String l) { this.l = l; } public String label() { return l; }
    }

    public enum AccentMode implements Labeled {
        COVER("Album art"), SPOTIFY("Spotify green"), CUSTOM("Custom"), RAINBOW("Rainbow");
        private final String l; AccentMode(String l) { this.l = l; } public String label() { return l; }
    }

    public enum ThemePreset implements Labeled {
        MIDNIGHT("Midnight"), OLED("OLED"), GLASS("Glass"), OCEAN("Ocean"), ROSE("Rosé"), DAYLIGHT("Daylight");
        private final String l; ThemePreset(String l) { this.l = l; } public String label() { return l; }
    }

    public enum TextFont implements Labeled {
        MODERN("DM Sans"), MODERN_BOLD("DM Sans Bold"), DISPLAY("Unbounded"), MINECRAFT("Minecraft"), COOLFONT("PvP Coolfont");
        private final String l; TextFont(String l) { this.l = l; } public String label() { return l; }
    }

    /** Lines alternate between a left and a right slot, leaving the middle of the view free. */
    public boolean splitActive() {
        return skySplit && (skyFollow || skyMode != SkyMode.WORLD);
    }

    public enum SkyMode implements Labeled {
        WORLD("3D in the world"), SCREEN("On screen"), BOTH("Both");
        private final String l; SkyMode(String l) { this.l = l; } public String label() { return l; }
    }

    public enum SkyPlacement implements Labeled {
        CENTER("In front"), LEFT("Left side"), RIGHT("Right side"), ALTERNATE("Alternating sides"), SKY("High in the sky");
        private final String l; SkyPlacement(String l) { this.l = l; } public String label() { return l; }
    }

    public enum SkyIntro implements Labeled {
        CINEMATIC("Cinematic"), RISE("Rise"), POP("Pop"), TYPEWRITER("Typewriter"), FADE("Fade"), WAVE("Wave"), DROP("Drop"), BLUR("Focus");
        private final String l; SkyIntro(String l) { this.l = l; } public String label() { return l; }
    }

    public enum SkyOutro implements Labeled {
        ZOOM_IN("Zoom in"), ZOOM_OUT("Zoom out"), FADE("Fade"), FLOAT_UP("Float up"), SHATTER("Shatter");
        private final String l; SkyOutro(String l) { this.l = l; } public String label() { return l; }
    }

    public enum SkyColorMode implements Labeled {
        ACCENT("Theme accent"), COVER("Album art"), CUSTOM("Custom"), RAINBOW("Rainbow");
        private final String l; SkyColorMode(String l) { this.l = l; } public String label() { return l; }
    }

    public enum LyricFont implements Labeled {
        BOLD("DM Sans Bold"), MEDIUM("DM Sans"), DISPLAY("Unbounded"), MINECRAFT("Minecraft"), COOLFONT("PvP Coolfont");
        private final String l; LyricFont(String l) { this.l = l; } public String label() { return l; }
    }

    // ------------------------------------------------------------------ general
    public boolean enabled = true;
    public boolean showChatFeedback = true;
    public boolean uiSounds = true;
    public boolean animations = true;
    public boolean audioDuckingEnabled = false;
    public float duckingMultiplier = 0.35f;
    public boolean checkForUpdates = true;
    public boolean metricsEnabled = true;
    public String anonymousInstallId = UUID.randomUUID().toString();
    public String customClientId = "";
    public int volume = 80;
    public Set<String> likedTracks = new HashSet<>();
    public boolean mainMenuPlayer = true;

    // ------------------------------------------------------------------ theme
    public ThemePreset theme = ThemePreset.MIDNIGHT;
    public AccentMode accentMode = AccentMode.COVER;
    public int accentColor = 0x1ED760;
    public int windowOpacity = 97;          // % of the hub window background
    public int backdropDim = 55;            // % darkening of the game behind the hub
    public boolean coverBackdrop = true;    // the hub glows with the album colours
    public TextFont uiFont = TextFont.MODERN;

    // ------------------------------------------------------------------ HUD
    public HudStyle hudStyle = HudStyle.CARD;
    public Anchor hudAnchor = Anchor.TOP_RIGHT;
    public int hudOffsetX = 6;
    public int hudOffsetY = 6;
    public int hudScale = 100;              // 50..200 %
    public int hudWidth = 100;              // 70..160 %
    public int hudCorner = 8;               // 0..16 px
    public int hudBgColor = 0x0D0E12;
    public int hudBgOpacity = 84;           // 0..100 %
    public boolean hudBorder = false;
    public int hudBorderColor = 0xFFFFFF;
    public boolean hudShadow = true;
    public boolean hudGlow = true;
    public boolean hudAccentBar = false;
    public boolean hudCoverTint = true;
    public boolean hudShowCover = true;
    public boolean hudShowTitle = true;
    public boolean hudShowArtist = true;
    public boolean hudShowProgress = true;
    public boolean hudShowTime = true;
    public boolean hudShowRemaining = false;
    public boolean hudEqualizer = true;
    public boolean hudSpinCover = true;
    public boolean hudPauseDim = true;
    public ProgressStyle hudProgress = ProgressStyle.BAR;
    public boolean hudLyrics = true;
    public int hudLyricsColor = 0xFFFFFF;
    public int hudTitleColor = 0xFFFFFF;
    public int hudArtistColor = 0xB4B9C6;
    public int hudTimeColor = 0x8F95A6;
    public TextFont hudFont = TextFont.MODERN;
    public boolean hudBoldTitle = true;
    public boolean hudTextShadow = false;
    public int hudScrollSpeed = 26;         // px / s
    public int hudScrollPause = 1500;       // ms
    public boolean hudShowIdle = false;
    public boolean hudAutoHide = false;
    public int hudAutoHideSeconds = 8;
    public boolean hudChatControls = true;
    public boolean hudLikeButton = true;

    // ------------------------------------------------------------------ sky lyrics
    public boolean skyEnabled = true;
    public SkyMode skyMode = SkyMode.WORLD;
    public SkyPlacement skyPlacement = SkyPlacement.CENTER;
    public int skySideSpread = 10;
    public float skyDistance = 4.5f;
    public float skyHeight = 0.5f;
    public int skyScale = 100;
    public boolean skyFollow = false;
    public boolean skySplit = false;        // follow / on-screen: alternate left and right, keep the centre clear
    public boolean skyBillboard = false;
    public boolean skyChunks = true;
    public int skyOffsetMs = 0;
    public int skyStack = 3;
    public SkyIntro skyIntro = SkyIntro.CINEMATIC;
    public SkyOutro skyOutro = SkyOutro.ZOOM_IN;
    public boolean skyBounce = true;
    public boolean skyHighlight = true;
    public boolean skyGlow = true;
    public int skyGlowStrength = 55;
    public int skyGlowSize = 100;
    public boolean skyRays = false;
    public boolean skySparks = true;
    public SkyColorMode skyColorMode = SkyColorMode.ACCENT;
    public int skyTextColor = 0xFFFFFF;
    public int skySungColor = 0x1ED760;
    public int skyGlowColor = 0x1ED760;
    public boolean skyShadow = true;
    public int skyShadowColor = 0x16161A;
    public LyricFont skyFont = LyricFont.BOLD;
    public boolean skyTitleBanner = true;
    public boolean skyNotes = true;
    public boolean skySeeThrough = false;
    public int skyScreenY = 78;             // on-screen lyrics: % of the screen height
    public int skyScreenSize = 100;         // on-screen lyrics: text size %

    // ------------------------------------------------------------------ persistence

    private transient boolean dirty;
    private transient long dirtySince;

    public static ModConfig getInstance() {
        if (INSTANCE == null) {
            INSTANCE = load();
        }
        return INSTANCE;
    }

    public static ModConfig get() {
        return getInstance();
    }

    private static ModConfig load() {
        ModConfig cfg = new ModConfig();
        if (FILE.exists()) {
            try (Reader reader = Files.newBufferedReader(FILE.toPath(), StandardCharsets.UTF_8)) {
                com.google.gson.JsonElement root = com.google.gson.JsonParser.parseReader(reader);
                if (root != null && root.isJsonObject()) {
                    com.google.gson.JsonObject o = root.getAsJsonObject();
                    // field by field, so an old or hand-edited file only loses the values that no longer fit
                    for (java.lang.reflect.Field f : ModConfig.class.getDeclaredFields()) {
                        int mod = f.getModifiers();
                        if (java.lang.reflect.Modifier.isStatic(mod) || java.lang.reflect.Modifier.isTransient(mod)) continue;
                        if (!o.has(f.getName())) continue;
                        try {
                            Object v = GSON.fromJson(o.get(f.getName()), f.getGenericType());
                            if (v != null) f.set(cfg, v);
                        } catch (Exception ignored) {
                        }
                    }
                }
            } catch (Exception e) {
                ESpotyMod.LOGGER.warn("eSpoty config unreadable, using defaults: {}", e.toString());
            }
        }
        cfg.sanitize();
        cfg.save();
        return cfg;
    }

    /** Fills values an older or hand-edited file left out, and clamps everything into range. */
    private void sanitize() {
        ModConfig d = new ModConfig();
        if (likedTracks == null) likedTracks = new HashSet<>();
        if (anonymousInstallId == null || anonymousInstallId.isEmpty()) anonymousInstallId = UUID.randomUUID().toString();
        if (customClientId == null) customClientId = "";
        if (theme == null) theme = d.theme;
        if (accentMode == null) accentMode = d.accentMode;
        if (uiFont == null) uiFont = d.uiFont;
        if (hudStyle == null) hudStyle = d.hudStyle;
        if (hudAnchor == null) hudAnchor = d.hudAnchor;
        if (hudProgress == null) hudProgress = d.hudProgress;
        if (hudFont == null) hudFont = d.hudFont;
        if (skyMode == null) skyMode = d.skyMode;
        if (skyPlacement == null) skyPlacement = d.skyPlacement;
        if (skyIntro == null) skyIntro = d.skyIntro;
        if (skyOutro == null) skyOutro = d.skyOutro;
        if (skyColorMode == null) skyColorMode = d.skyColorMode;
        if (skyFont == null) skyFont = d.skyFont;
        windowOpacity = clamp(windowOpacity, 40, 100);
        backdropDim = clamp(backdropDim, 0, 90);
        hudScale = clamp(hudScale, 50, 200);
        hudWidth = clamp(hudWidth, 70, 160);
        hudCorner = clamp(hudCorner, 0, 16);
        hudBgOpacity = clamp(hudBgOpacity, 0, 100);
        hudScrollSpeed = clamp(hudScrollSpeed, 8, 90);
        hudScrollPause = clamp(hudScrollPause, 0, 5000);
        hudAutoHideSeconds = clamp(hudAutoHideSeconds, 2, 60);
        skySideSpread = clamp(skySideSpread, 0, 40);
        skyDistance = Math.max(2.0f, Math.min(12.0f, skyDistance));
        skyHeight = Math.max(-2.0f, Math.min(6.0f, skyHeight));
        skyScale = clamp(skyScale, 30, 250);
        skyOffsetMs = clamp(skyOffsetMs, -2000, 2000);
        skyStack = clamp(skyStack, 1, 5);
        skyGlowStrength = clamp(skyGlowStrength, 0, 100);
        skyGlowSize = clamp(skyGlowSize, 50, 200);
        skyScreenY = clamp(skyScreenY, 5, 95);
        skyScreenSize = clamp(skyScreenSize, 50, 200);
        volume = clamp(volume, 0, 100);
        duckingMultiplier = Math.max(0.05f, Math.min(1.0f, duckingMultiplier));
    }

    private static int clamp(int v, int lo, int hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    public void save() {
        dirty = false;
        try {
            File parent = FILE.getParentFile();
            if (!parent.exists()) parent.mkdirs();
            try (Writer writer = Files.newBufferedWriter(FILE.toPath(), StandardCharsets.UTF_8)) {
                GSON.toJson(this, writer);
            }
        } catch (Exception e) {
            ESpotyMod.LOGGER.error("Failed to save eSpoty config", e);
        }
    }

    /** Marks the config as changed; it is written shortly after (see {@link #tick()}). */
    public void markDirty() {
        if (!dirty) dirtySince = System.currentTimeMillis();
        dirty = true;
    }

    /** Called every client tick: writes pending changes once they settled for a moment. */
    public void tick() {
        if (dirty && System.currentTimeMillis() - dirtySince > 600L) {
            save();
        }
    }

    public void flush() {
        if (dirty) save();
    }

    public void resetSection(String section) {
        ModConfig d = new ModConfig();
        try {
            for (java.lang.reflect.Field f : ModConfig.class.getDeclaredFields()) {
                int mod = f.getModifiers();
                if (java.lang.reflect.Modifier.isStatic(mod) || java.lang.reflect.Modifier.isTransient(mod)) continue;
                if (f.getName().startsWith(section)) {
                    f.set(this, f.get(d));
                }
            }
        } catch (Exception e) {
            ESpotyMod.LOGGER.error("Failed to reset config section {}", section, e);
        }
        save();
    }

    // ------------------------------------------------------------------ accessors used by the backend

    public boolean isTrackLiked(String trackKey) {
        return trackKey != null && likedTracks.contains(trackKey);
    }

    public boolean toggleTrackLiked(String trackKey) {
        if (trackKey == null || trackKey.isEmpty()) return false;
        boolean nowLiked = !likedTracks.remove(trackKey);
        if (nowLiked) likedTracks.add(trackKey);
        save();
        return nowLiked;
    }

    public String getCustomClientId() {
        return customClientId != null ? customClientId.trim() : "";
    }

    public void setCustomClientId(String id) {
        customClientId = id != null ? id.trim() : "";
        save();
    }

    public int getVolume() {
        return volume;
    }

    public void setVolume(int v) {
        volume = clamp(v, 0, 100);
        markDirty();
    }

    public boolean isMetricsEnabled() {
        return metricsEnabled;
    }

    public boolean isCheckForUpdates() {
        return checkForUpdates;
    }

    public boolean isShowChatFeedback() {
        return showChatFeedback;
    }

    public String getAnonymousInstallId() {
        return anonymousInstallId;
    }
}
