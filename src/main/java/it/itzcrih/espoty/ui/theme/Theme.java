package it.itzcrih.espoty.ui.theme;

import it.itzcrih.espoty.config.ModConfig;
import it.itzcrih.espoty.ui.anim.Frame;
import it.itzcrih.espoty.ui.gfx.Col;

/**
 * Design tokens. Surfaces come from the selected preset, the accent is resolved from the accent mode
 * (album art / Spotify green / custom / rainbow) and eased so colour changes glide instead of jumping.
 */
public final class Theme {
    private Theme() {}

    public static final int SPOTIFY_GREEN = 0x1ED760;

    // current tokens (rgb, no alpha)
    public static int bg, surface, surface2, surfaceHover, border, text, textDim, textMuted, shadow;
    public static boolean light;

    private static float ar = 0.12f, ag = 0.84f, ab = 0.38f;
    private static float br = 0.5f, bgc = 0.5f, bb = 0.5f;
    private static boolean init;
    private static long frame = -1;

    /** Refreshes the tokens; cheap, called at the start of every UI frame. */
    public static void update() {
        long f = Frame.id();
        if (f == frame) return;
        frame = f;
        ModConfig c = ModConfig.get();
        switch (c.theme) {
            case OLED:
                set(0x000000, 0x0B0B0C, 0x141416, 0x1C1C1F, 0x26262A, 0xF5F5F7, 0xA6A8AE, 0x6A6C72, false);
                break;
            case GLASS:
                set(0x0F131A, 0x1A2029, 0x232A35, 0x2C3542, 0x3A4454, 0xF4F7FB, 0xB2BBC8, 0x7A8494, false);
                break;
            case OCEAN:
                set(0x08111F, 0x0F1B2D, 0x16253B, 0x1E3049, 0x2A3E5C, 0xEEF4FF, 0xA4B4CE, 0x6B7C98, false);
                break;
            case ROSE:
                set(0x140E12, 0x1E161B, 0x281D24, 0x33252E, 0x42303C, 0xFBF1F5, 0xC7AEBA, 0x8A7380, false);
                break;
            case DAYLIGHT:
                set(0xEEF0F4, 0xFFFFFF, 0xF3F4F7, 0xE7E9EF, 0xD9DCE3, 0x15171C, 0x4F5563, 0x8A909C, true);
                break;
            default:
                set(0x0D0E12, 0x15171C, 0x1C1F26, 0x252832, 0x2E323D, 0xF3F4F6, 0xAAB0BC, 0x6F7584, false);
                break;
        }
        int target = accentTarget(c.accentMode, c.accentColor);
        int second = AlbumPalette.active() && c.accentMode == ModConfig.AccentMode.COVER ? AlbumPalette.second() : Col.lighten(target, 0.35f);
        float dt = Frame.dt();
        float k = c.animations ? 1.0f - (float) Math.exp(-4.5f * dt) : 1.0f;
        float tr = ((target >> 16) & 255) / 255f, tg = ((target >> 8) & 255) / 255f, tb = (target & 255) / 255f;
        float sr = ((second >> 16) & 255) / 255f, sg = ((second >> 8) & 255) / 255f, sb = (second & 255) / 255f;
        if (!init) {
            init = true;
            ar = tr; ag = tg; ab = tb;
            br = sr; bgc = sg; bb = sb;
        }
        ar += (tr - ar) * k; ag += (tg - ag) * k; ab += (tb - ab) * k;
        br += (sr - br) * k; bgc += (sg - bgc) * k; bb += (sb - bb) * k;
    }

    private static void set(int bg0, int s, int s2, int sh, int b, int t, int td, int tm, boolean l) {
        bg = bg0;
        surface = s;
        surface2 = s2;
        surfaceHover = sh;
        border = b;
        text = t;
        textDim = td;
        textMuted = tm;
        light = l;
        shadow = 0x000000;
    }

    public static int accentTarget(ModConfig.AccentMode mode, int custom) {
        switch (mode) {
            case SPOTIFY: return SPOTIFY_GREEN;
            case CUSTOM: return custom & 0xFFFFFF;
            case RAINBOW: return Col.hsv(Frame.now() % 14000L / 14000.0f, 0.6f, 1.0f);
            default: return AlbumPalette.active() ? AlbumPalette.vivid() : SPOTIFY_GREEN;
        }
    }

    /** The eased accent colour (rgb). */
    public static int accent() {
        return ((int) (ar * 255) << 16) | ((int) (ag * 255) << 8) | (int) (ab * 255);
    }

    /** A second colour that goes with the accent (album art secondary colour when available). */
    public static int accent2() {
        return ((int) (br * 255) << 16) | ((int) (bgc * 255) << 8) | (int) (bb * 255);
    }

    /** Text colour readable on top of the accent. */
    public static int onAccent() {
        return Col.onColor(accent());
    }

    public static int windowAlpha() {
        return Math.round(ModConfig.get().windowOpacity / 100.0f * 255.0f);
    }
}
