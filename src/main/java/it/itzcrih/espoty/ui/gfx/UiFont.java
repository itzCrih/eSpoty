package it.itzcrih.espoty.ui.gfx;

import it.itzcrih.espoty.config.ModConfig;

/** Fonts shipped with the mod (assets/espoty/font) plus Minecraft's own. */
public enum UiFont {
    UI("espoty", "ui"),
    UI_SEMIBOLD("espoty", "ui_semibold"),
    UI_BOLD("espoty", "ui_bold"),
    DISPLAY("espoty", "display"),
    LYRIC_BOLD("espoty", "lyric_bold"),
    LYRIC_MEDIUM("espoty", "lyric_medium"),
    LYRIC_DISPLAY("espoty", "lyric_display"),
    COOLFONT("espoty", "coolfont"),
    MINECRAFT("minecraft", "default");

    public final String namespace;
    public final String path;
    /** Platform-side cache (the Style / font description for this font). */
    public Object handle;

    UiFont(String namespace, String path) {
        this.namespace = namespace;
        this.path = path;
    }

    public boolean isVanilla() {
        return this == MINECRAFT;
    }

    // ------------------------------------------------------------------ resolution of the configurable fonts

    public static UiFont regular() {
        return of(ModConfig.get().uiFont, false);
    }

    public static UiFont bold() {
        return of(ModConfig.get().uiFont, true);
    }

    public static UiFont of(ModConfig.TextFont f, boolean bold) {
        switch (f) {
            case MINECRAFT: return MINECRAFT;
            case COOLFONT: return COOLFONT;
            case DISPLAY: return bold ? DISPLAY : UI;
            case MODERN_BOLD: return UI_BOLD;
            default: return bold ? UI_BOLD : UI;
        }
    }

    public static UiFont lyric(ModConfig.LyricFont f) {
        switch (f) {
            case MEDIUM: return LYRIC_MEDIUM;
            case DISPLAY: return LYRIC_DISPLAY;
            case MINECRAFT: return MINECRAFT;
            case COOLFONT: return COOLFONT;
            default: return LYRIC_BOLD;
        }
    }
}
