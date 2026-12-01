package it.itzcrih.espoty.ui.art;

import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;

/** Procedural cover art for demo / preview tracks ("demo:&lt;n&gt;" urls). */
final class DemoArt {
    private DemoArt() {}

    static BufferedImage make(String url) {
        int seed = url.hashCode();
        float h = ((seed >>> 3) % 360) / 360.0f;
        int s = 512;
        BufferedImage img = new BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setPaint(new GradientPaint(0, 0, Color.getHSBColor(h, 0.75f, 0.55f), s, s, Color.getHSBColor(h + 0.12f, 0.8f, 0.18f)));
        g.fillRect(0, 0, s, s);
        g.setPaint(new RadialGradientPaint(new Point2D.Float(s * 0.68f, s * 0.32f), s * 0.55f,
                new float[]{0f, 1f}, new Color[]{Color.getHSBColor(h + 0.55f, 0.65f, 1.0f), new Color(0, 0, 0, 0)}));
        g.fillRect(0, 0, s, s);
        g.setColor(new Color(255, 255, 255, 46));
        for (int i = 0; i < 5; i++) {
            float r = s * (0.18f + i * 0.11f);
            g.setStroke(new java.awt.BasicStroke(5f));
            g.draw(new Ellipse2D.Float(s * 0.3f - r, s * 0.72f - r, r * 2, r * 2));
        }
        g.dispose();
        return img;
    }
}
