package it.itzcrih.espoty.ui.widget;

import it.itzcrih.espoty.config.ModConfig;
import it.itzcrih.espoty.platform.Mc;

/** UI sound effects (assets/espoty/sounds). */
public final class Sounds {
    private Sounds() {}

    private static long lastHover;

    public static void play(String name, float pitch, float volume) {
        if (!ModConfig.get().uiSounds) return;
        Mc.playSound("espoty:" + name, pitch, volume);
    }

    public static void click() {
        play("click", 1.0f, 0.55f);
    }

    public static void toggle(boolean on) {
        play("toggle", on ? 1.12f : 0.92f, 0.5f);
    }

    public static void hover() {
        long now = System.currentTimeMillis();
        if (now - lastHover < 70L) return;
        lastHover = now;
        play("hover", 1.0f, 0.18f);
    }

    public static void open() {
        play("open", 1.0f, 0.5f);
    }

    public static void close() {
        play("close", 1.0f, 0.45f);
    }

    public static void tab() {
        play("collapse", 1.15f, 0.35f);
    }

    public static void type() {
        play("type", 0.95f + (float) Math.random() * 0.1f, 0.3f);
    }
}
