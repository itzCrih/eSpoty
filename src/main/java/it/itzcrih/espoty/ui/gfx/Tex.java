package it.itzcrih.espoty.ui.gfx;

/**
 * A texture the UI can draw. {@code path} is a resource location ("espoty:textures/gui/circle.png") or
 * the id of a texture uploaded at runtime; {@code handle} is filled in by the platform layer.
 */
public final class Tex {
    public final String path;
    public final int width;
    public final int height;
    public Object handle;

    public Tex(String path, int width, int height) {
        this.path = path;
        this.width = width;
        this.height = height;
    }

    public static Tex gui(String name, int w, int h) {
        return new Tex("espoty:textures/gui/" + name + ".png", w, h);
    }

    // shape textures (all 128 x 128 unless noted, linear filtered)
    public static final Tex CIRCLE = gui("circle", 128, 128);
    public static final Tex RING_THIN = gui("ring_thin", 128, 128);
    public static final Tex RING = gui("ring", 128, 128);
    public static final Tex RING_THICK = gui("ring_thick", 128, 128);
    public static final Tex SHADOW = gui("shadow", 128, 128);
    public static final Tex GLOW = gui("glow", 128, 128);
    public static final Tex RAMP = gui("ramp", 256, 4);

    // icons
    public static Tex icon(String name) {
        return gui("icon/" + name, 128, 128);
    }

    public static final Tex I_PLAY = icon("play");
    public static final Tex I_PAUSE = icon("pause");
    public static final Tex I_NEXT = icon("next");
    public static final Tex I_PREV = icon("prev");
    public static final Tex I_SHUFFLE = icon("shuffle");
    public static final Tex I_REPEAT = icon("repeat");
    public static final Tex I_REPEAT_ONE = icon("repeat_one");
    public static final Tex I_HEART = icon("heart");
    public static final Tex I_HEART_FILLED = icon("heart_filled");
    public static final Tex I_VOLUME = icon("volume");
    public static final Tex I_VOLUME_MUTE = icon("volume_mute");
    public static final Tex I_CLOSE = icon("close");
    public static final Tex I_REFRESH = icon("refresh");
    public static final Tex I_SPOTIFY = icon("spotify");
    public static final Tex I_CHEVRON = icon("chevron");
    public static final Tex I_CHECK = icon("check");
    public static final Tex I_PLUS = icon("plus");
    public static final Tex I_CLOUD = icon("cloud");
    public static final Tex I_PALETTE = icon("palette");
    public static final Tex I_MOVE = icon("move");
    public static final Tex I_SPARKLE = icon("sparkle");
    public static final Tex I_TAB_HUD = icon("tab_hud");
    public static final Tex I_TAB_LYRICS = icon("tab_lyrics");
    public static final Tex I_TAB_PLAYER = icon("tab_player");
    public static final Tex I_TAB_QUEUE = icon("tab_queue");
    public static final Tex I_TAB_SETTINGS = icon("tab_settings");
    public static final Tex I_TAB_SKY = icon("tab_themes");
}
