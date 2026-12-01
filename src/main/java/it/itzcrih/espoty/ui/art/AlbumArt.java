package it.itzcrih.espoty.ui.art;

import it.itzcrih.espoty.ESpotyMod;
import it.itzcrih.espoty.platform.Mc;
import it.itzcrih.espoty.ui.gfx.Tex;
import it.itzcrih.espoty.ui.theme.AlbumPalette;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Downloads cover art, resamples it smoothly, bakes anti-aliased rounded / circular versions (so no
 * shader is needed to round the corners on any Minecraft version) and extracts the colour palette.
 */
public final class AlbumArt {
    public static final int SIZE = 256;

    public static final class Art {
        public final String url;
        public final Tex rounded;
        public final Tex circle;
        public final AlbumPalette.Colors colors;

        Art(String url, Tex rounded, Tex circle, AlbumPalette.Colors colors) {
            this.url = url;
            this.rounded = rounded;
            this.circle = circle;
            this.colors = colors;
        }
    }

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)
            .connectTimeout(Duration.ofSeconds(6))
            .build();

    private static final Map<String, Art> CACHE = new LinkedHashMap<>(16, 0.75f, true);
    private static final Set<String> LOADING = ConcurrentHashMap.newKeySet();
    private static final Set<String> FAILED = ConcurrentHashMap.newKeySet();
    private static int counter;

    private AlbumArt() {}

    /** The art for this url, or null while it is loading (loading starts on the first call). */
    public static synchronized Art get(String url) {
        if (url == null || url.isEmpty()) return null;
        Art a = CACHE.get(url);
        if (a != null) return a;
        if (!FAILED.contains(url) && LOADING.add(url)) load(url);
        return null;
    }

    /** Starts loading without waiting. */
    public static void prefetch(String url) {
        get(url);
    }

    public static synchronized void clear() {
        for (Art a : CACHE.values()) {
            Mc.release(a.rounded);
            Mc.release(a.circle);
        }
        CACHE.clear();
        FAILED.clear();
    }

    private static void load(String url) {
        Thread t = new Thread(() -> {
            try {
                BufferedImage img;
                if (url.startsWith("demo:")) {
                    img = DemoArt.make(url);
                } else {
                    HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                            .header("User-Agent", "eSpoty Minecraft Mod")
                            .timeout(Duration.ofSeconds(10))
                            .GET().build();
                    HttpResponse<byte[]> resp = HTTP.send(req, HttpResponse.BodyHandlers.ofByteArray());
                    if (resp.statusCode() != 200) throw new IllegalStateException("HTTP " + resp.statusCode());
                    img = ImageIO.read(new ByteArrayInputStream(resp.body()));
                }
                if (img == null) throw new IllegalStateException("unreadable image");
                BufferedImage sq = resample(img, SIZE);
                AlbumPalette.Colors colors = AlbumPalette.analyse(sq);
                int[] px = sq.getRGB(0, 0, SIZE, SIZE, null, 0, SIZE);
                int[] rounded = mask(px, SIZE, SIZE * 0.11f);
                int[] circle = mask(px, SIZE, SIZE * 0.5f);
                Mc.runOnMain(() -> {
                    try {
                        int id = ++counter;
                        Tex r = Mc.upload("art_r_" + id, SIZE, SIZE, rounded);
                        Tex c = Mc.upload("art_c_" + id, SIZE, SIZE, circle);
                        synchronized (AlbumArt.class) {
                            CACHE.put(url, new Art(url, r, c, colors));
                            while (CACHE.size() > 64) {
                                Map.Entry<String, Art> eldest = CACHE.entrySet().iterator().next();
                                CACHE.remove(eldest.getKey());
                                Mc.release(eldest.getValue().rounded);
                                Mc.release(eldest.getValue().circle);
                            }
                        }
                    } catch (Throwable th) {
                        ESpotyMod.LOGGER.warn("Could not upload album art: {}", th.toString());
                        FAILED.add(url);
                    } finally {
                        LOADING.remove(url);
                    }
                });
            } catch (Throwable th) {
                ESpotyMod.LOGGER.debug("Album art download failed for {}: {}", url, th.toString());
                FAILED.add(url);
                LOADING.remove(url);
            }
        }, "eSpoty-Art");
        t.setDaemon(true);
        t.start();
    }

    /** High quality square resize (centre crop, progressive halving then bicubic). */
    static BufferedImage resample(BufferedImage src, int size) {
        int w = src.getWidth(), h = src.getHeight();
        int s = Math.min(w, h);
        BufferedImage cur = new BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g0 = cur.createGraphics();
        g0.drawImage(src, -(w - s) / 2, -(h - s) / 2, null);
        g0.dispose();
        while (cur.getWidth() / 2 >= size) {
            int n = cur.getWidth() / 2;
            BufferedImage half = new BufferedImage(n, n, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = half.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(cur, 0, 0, n, n, null);
            g.dispose();
            cur = half;
        }
        BufferedImage out = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(cur, 0, 0, size, size, null);
        g.dispose();
        return out;
    }

    /** Copies the pixels with an anti-aliased rounded-rectangle alpha mask of radius r. */
    static int[] mask(int[] px, int size, float r) {
        int[] out = new int[px.length];
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                int i = y * size + x;
                float cov = coverage(x, y, size, r);
                int p = px[i];
                int a = Math.round(((p >>> 24) & 255) * cov);
                out[i] = (a << 24) | (p & 0xFFFFFF);
            }
        }
        return out;
    }

    private static float coverage(int x, int y, int size, float r) {
        float cx = x < r ? r : (x >= size - r ? size - r : -1);
        float cy = y < r ? r : (y >= size - r ? size - r : -1);
        if (cx < 0 || cy < 0) return 1.0f;
        int inside = 0;
        for (int sy = 0; sy < 4; sy++) {
            for (int sx = 0; sx < 4; sx++) {
                float px = x + (sx + 0.5f) / 4.0f, py = y + (sy + 0.5f) / 4.0f;
                float dx = px - cx, dy = py - cy;
                if (dx * dx + dy * dy <= r * r) inside++;
            }
        }
        return inside / 16.0f;
    }
}
