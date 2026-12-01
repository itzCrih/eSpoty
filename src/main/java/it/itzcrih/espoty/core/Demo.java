package it.itzcrih.espoty.core;

import it.itzcrih.espoty.lyrics.LyricLine;

import java.util.ArrayList;
import java.util.List;

/** Fake tracks with synced lyrics, used for previews and -Despoty.demo=true. */
final class Demo {
    private Demo() {}

    private static final String[][] TRACKS = {
            {"Neon Skyline", "Aurora Fields", "Midnight Drive"},
            {"A Very Long Song Title That Has To Scroll (Extended Mix)", "Test Artist feat. Another Artist & Friends", "Long Names"},
            {"Paper Moons", "Lumen", "Paper Moons"},
    };

    private static final String[] LINES = {
            "City lights are humming softly",
            "Every window paints the night",
            "We keep driving past the morning",
            "Chasing echoes made of light",
            "",
            "Hold the moment, let it linger",
            "Turn the volume to the stars",
            "All the colours in the skyline",
            "Fall like music into ours",
            "Neon skyline",
            "Carry me home",
    };

    static boolean playing = true, shuffle, liked;
    static int repeat, volume = 72, index;
    private static long base = System.currentTimeMillis() - 14000L, pausedAt = -1;
    private static final long DURATION = 196000L;
    private static List<LyricLine> lyrics;

    static Playback.Track track() {
        Playback.Track t = new Playback.Track();
        String[] d = TRACKS[index % TRACKS.length];
        t.title = d[0];
        t.artist = d[1];
        t.album = d[2];
        t.key = t.title + " - " + t.artist;
        t.artUrl = "demo:" + index;
        t.durationMs = DURATION;
        t.playing = playing;
        t.shuffle = shuffle;
        t.liked = liked;
        t.repeat = repeat == 0 ? "off" : (repeat == 1 ? "context" : "track");
        t.volume = volume;
        t.demo = true;
        return t;
    }

    static long position() {
        long now = playing ? System.currentTimeMillis() : pausedAt;
        long p = now - base;
        if (p >= DURATION) {
            base = System.currentTimeMillis();
            p = 0;
        }
        return Math.max(0, p);
    }

    static void togglePlay() {
        if (playing) {
            pausedAt = System.currentTimeMillis();
        } else {
            base += System.currentTimeMillis() - pausedAt;
        }
        playing = !playing;
    }

    static void skip(int dir) {
        index = Math.floorMod(index + dir, TRACKS.length);
        base = System.currentTimeMillis();
        pausedAt = base;
    }

    static void seek(long ms) {
        long now = playing ? System.currentTimeMillis() : pausedAt;
        base = now - ms;
    }

    static List<LyricLine> lyrics() {
        if (lyrics == null) {
            List<LyricLine> l = new ArrayList<>();
            long t = 6000L;
            for (int rep = 0; rep < 4; rep++) {
                for (String s : LINES) {
                    l.add(new LyricLine(t, s));
                    t += s.isEmpty() ? 2600L : 3400L + s.length() * 25L;
                }
            }
            lyrics = l;
        }
        return lyrics;
    }
}
