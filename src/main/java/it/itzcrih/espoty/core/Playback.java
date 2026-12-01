package it.itzcrih.espoty.core;

import it.itzcrih.espoty.lyrics.LyricLine;
import it.itzcrih.espoty.lyrics.LyricsManager;
import it.itzcrih.espoty.spotify.SpotifyStateManager;
import it.itzcrih.espoty.spotify.models.PlaybackState;
import it.itzcrih.espoty.ui.art.AlbumArt;
import it.itzcrih.espoty.ui.theme.AlbumPalette;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * One view of "what is playing" for the whole UI: the real Spotify session, or a demo track
 * (-Despoty.demo=true, or forced by previews) so every screen can be shown without Spotify.
 */
public final class Playback {
    private Playback() {}

    public static final boolean DEMO_FLAG = Boolean.getBoolean("espoty.demo");

    public static final class Track {
        public String key = "", title = "", artist = "", album = "", artUrl = "";
        public long durationMs;
        public boolean playing, shuffle, liked, ad, demo;
        public String repeat = "off";
        public int volume = -1;
        public boolean canPlayPause = true, canNext = true, canPrev = true, canSeek = true, canShuffle = true, canRepeat = true;
    }

    private static Track cachedReal;
    private static PlaybackState cachedState;
    private static boolean previewDemo;
    private static long previewUntil;

    /** Keeps the demo track on while a preview is visible (HUD editor, settings pages). */
    public static void previewDemo() {
        previewUntil = System.currentTimeMillis() + 400L;
    }

    public static boolean demoActive() {
        if (DEMO_FLAG) return real() == null;
        return System.currentTimeMillis() < previewUntil && real() == null;
    }

    public static Track current() {
        Track r = real();
        if (r != null) return r;
        if (DEMO_FLAG || System.currentTimeMillis() < previewUntil) return Demo.track();
        return null;
    }

    /** The real Spotify track, or null. */
    public static Track real() {
        SpotifyStateManager sm = SpotifyStateManager.getInstance();
        PlaybackState s = sm.getCurrentState();
        if (s == null || s.getTrackName() == null || s.getTrackName().isEmpty()) return null;
        if (s == cachedState && cachedReal != null) {
            cachedReal.liked = sm.isCurrentTrackLiked() || cachedReal.liked;
            return cachedReal;
        }
        Track t = new Track();
        t.title = s.getTrackName();
        t.artist = s.getArtistNames();
        t.album = s.getAlbumName();
        t.artUrl = s.getAlbumArtUrl();
        t.durationMs = s.getDurationMs();
        t.playing = s.isPlaying();
        t.shuffle = s.isShuffleState();
        t.repeat = s.getRepeatState() == null ? "off" : s.getRepeatState();
        t.volume = s.getVolumePercent();
        t.ad = s.isAd();
        t.key = t.title + " - " + t.artist;
        t.liked = sm.isCurrentTrackLiked() || it.itzcrih.espoty.config.ModConfig.get().isTrackLiked(t.key);
        t.canPlayPause = s.canPlayPause();
        t.canNext = s.canNext();
        t.canPrev = s.canPrev();
        t.canSeek = s.canSeek();
        t.canShuffle = s.canShuffle();
        t.canRepeat = s.canRepeat();
        cachedState = s;
        cachedReal = t;
        return t;
    }

    public static long position() {
        if (real() != null) return SpotifyStateManager.getInstance().getInterpolatedProgressMs();
        return Demo.position();
    }

    public static float progress() {
        Track t = current();
        if (t == null || t.durationMs <= 0) return 0;
        return Math.max(0, Math.min(1, position() / (float) t.durationMs));
    }

    public static boolean spotifyRunning() {
        return SpotifyStateManager.getInstance().isSpotifyRunning();
    }

    // ------------------------------------------------------------------ lyrics

    public static List<LyricLine> lyrics() {
        if (real() != null) {
            LyricsManager.SongLyrics l = LyricsManager.getInstance().getCurrentLyrics();
            if (l == null || !l.isSynced() || l.getLines() == null) return Collections.emptyList();
            return l.getLines();
        }
        if (current() != null) return Demo.lyrics();
        return Collections.emptyList();
    }

    /** Lyrics status for the UI: 0 none, 1 loading, 2 synced, 3 plain text only, 4 not found. */
    public static int lyricsStatus() {
        if (real() == null) return current() != null ? 2 : 0;
        LyricsManager.SongLyrics l = LyricsManager.getInstance().getCurrentLyrics();
        if (l == null) return 1;
        if (l.isSynced() && !l.getLines().isEmpty()) return 2;
        String p = l.getPlainLyrics();
        if (p != null && !p.isEmpty() && !p.startsWith("No lyrics") && !p.startsWith("Lyrics unavailable")) return 3;
        return 4;
    }

    public static List<String> plainLyrics() {
        LyricsManager.SongLyrics l = LyricsManager.getInstance().getCurrentLyrics();
        if (l == null || l.getPlainLyrics() == null) return Collections.emptyList();
        List<String> out = new ArrayList<>();
        for (String s : l.getPlainLyrics().split("\\r?\\n")) out.add(s.trim());
        return out;
    }

    /** Index of the line being sung at time ms (-1 before the first line). */
    public static int lineAt(List<LyricLine> lines, long ms) {
        int lo = 0, hi = lines.size() - 1, ans = -1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            if (lines.get(mid).getTimestampMs() <= ms) {
                ans = mid;
                lo = mid + 1;
            } else {
                hi = mid - 1;
            }
        }
        return ans;
    }

    // ------------------------------------------------------------------ art & palette

    /** Current cover (may be null while loading); also keeps the album palette in sync. */
    public static AlbumArt.Art art() {
        Track t = current();
        if (t == null || t.artUrl == null || t.artUrl.isEmpty()) {
            if (AlbumPalette.active() && t == null) AlbumPalette.clear();
            return null;
        }
        AlbumArt.Art a = AlbumArt.get(t.artUrl);
        if (a != null && !t.artUrl.equals(AlbumPalette.source())) {
            AlbumPalette.apply(t.artUrl, a.colors);
        }
        return a;
    }

    // ------------------------------------------------------------------ controls

    public static void togglePlay() {
        if (real() != null) SpotifyStateManager.getInstance().togglePlayPause();
        else if (current() != null) Demo.togglePlay();
    }

    public static void next() {
        if (real() != null) SpotifyStateManager.getInstance().next();
        else if (current() != null) Demo.skip(1);
    }

    public static void previous() {
        if (real() != null) SpotifyStateManager.getInstance().previous();
        else if (current() != null) Demo.skip(-1);
    }

    public static void seek(long ms) {
        if (real() != null) SpotifyStateManager.getInstance().seek(ms);
        else Demo.seek(ms);
    }

    public static void toggleShuffle() {
        if (real() != null) SpotifyStateManager.getInstance().toggleShuffle();
        else Demo.shuffle = !Demo.shuffle;
    }

    public static void cycleRepeat() {
        if (real() != null) SpotifyStateManager.getInstance().cycleRepeat();
        else Demo.repeat = (Demo.repeat + 1) % 3;
    }

    public static void setVolume(int v) {
        if (real() != null) SpotifyStateManager.getInstance().setVolume(v);
        else Demo.volume = v;
    }

    public static void toggleLike() {
        if (real() != null) SpotifyStateManager.getInstance().toggleCurrentTrackLiked();
        else Demo.liked = !Demo.liked;
        cachedState = null;
    }

    public static String time(long ms) {
        long s = Math.max(0L, ms) / 1000L;
        long h = s / 3600L, m = (s % 3600L) / 60L, sec = s % 60L;
        return h > 0 ? h + ":" + (m < 10 ? "0" : "") + m + ":" + (sec < 10 ? "0" : "") + sec : m + ":" + (sec < 10 ? "0" : "") + sec;
    }
}
