package it.itzcrih.espoty.spotify;

import it.itzcrih.espoty.ESpotyMod;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

public class ArtworkFinder {
    private static final String ITUNES_SEARCH_URL = "https://itunes.apple.com/search";
    private static final Gson GSON = new Gson();
    private static ArtworkFinder INSTANCE;

    private final HttpClient httpClient;
    private final Map<String, String> cache = new ConcurrentHashMap<>();

    public static synchronized ArtworkFinder getInstance() {
        if (INSTANCE == null) {
            INSTANCE = new ArtworkFinder();
        }
        return INSTANCE;
    }

    private ArtworkFinder() {
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    public CompletableFuture<String> findArtworkUrl(String title, String artist) {
        if (title == null || title.isEmpty()) {
            return CompletableFuture.completedFuture("");
        }

        String key = title.trim() + " - " + (artist != null ? artist.trim() : "");
        String cached = cache.get(key);
        if (cached != null) {
            return CompletableFuture.completedFuture(cached);
        }

        return CompletableFuture.supplyAsync(() -> {
            try {
                String term = title;
                if (artist != null && !artist.isEmpty()) {

                    String firstArtist = artist.split(",")[0].trim();
                    term = firstArtist + " " + title;
                }

                String url = ITUNES_SEARCH_URL + "?term=" + URLEncoder.encode(term, StandardCharsets.UTF_8)
                        + "&entity=song&limit=1";

                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(url))
                        .header("User-Agent", "eSpoty Minecraft Mod/" + it.itzcrih.espoty.update.UpdateChecker.getCurrentVersion())
                        .timeout(Duration.ofSeconds(6))
                        .GET()
                        .build();

                HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

                if (response.statusCode() == 200) {
                    JsonObject json = GSON.fromJson(response.body(), JsonObject.class);
                    if (json != null && json.has("results") && json.get("results").isJsonArray()) {
                        JsonArray results = json.getAsJsonArray("results");
                        if (!results.isEmpty()) {
                            JsonObject first = results.get(0).getAsJsonObject();
                            if (first.has("artworkUrl100")) {
                                String art = first.get("artworkUrl100").getAsString();

                                art = art.replace("100x100bb", "600x600bb");
                                cache.put(key, art);
                                return art;
                            }
                        }
                    }
                }
            } catch (Exception e) {
                ESpotyMod.LOGGER.debug("Could not find artwork for {}: {}", key, e.getMessage());
            }

            cache.put(key, "");
            return "";
        });
    }

    private final Map<String, String> trackArt = new ConcurrentHashMap<>();

    /**
     * Non-blocking cover lookup for a queue entry: returns the url once known, null while it is being
     * looked up (the lookup starts on the first call). Uses Spotify's public oEmbed for track uris,
     * then falls back to a title/artist search.
     */
    public String peekTrackArt(String uri, String title, String artist) {
        String key = (uri != null && !uri.isEmpty()) ? uri : (title + " - " + artist);
        String v = trackArt.get(key);
        if (v != null) return v.isEmpty() ? null : v;
        if (trackArt.putIfAbsent(key + "#loading", "1") != null) return null;
        CompletableFuture.supplyAsync(() -> oembed(uri)).thenCompose(u -> u != null && !u.isEmpty()
                ? CompletableFuture.completedFuture(u)
                : findArtworkUrl(title, artist)).whenComplete((u, err) -> trackArt.put(key, u == null ? "" : u));
        return null;
    }

    private String oembed(String uri) {
        if (uri == null || !uri.startsWith("spotify:track:")) return null;
        try {
            String page = "https://open.spotify.com/track/" + uri.substring("spotify:track:".length());
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("https://open.spotify.com/oembed?url=" + URLEncoder.encode(page, StandardCharsets.UTF_8)))
                    .header("User-Agent", "eSpoty Minecraft Mod")
                    .timeout(Duration.ofSeconds(6))
                    .GET().build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 200) {
                JsonObject json = GSON.fromJson(response.body(), JsonObject.class);
                if (json != null && json.has("thumbnail_url")) return json.get("thumbnail_url").getAsString();
            }
        } catch (Exception e) {
            ESpotyMod.LOGGER.debug("oEmbed lookup failed for {}: {}", uri, e.getMessage());
        }
        return null;
    }
}
