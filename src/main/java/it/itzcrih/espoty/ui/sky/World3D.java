package it.itzcrih.espoty.ui.sky;

import it.itzcrih.espoty.ui.gfx.UiFont;

/**
 * What the 3D sky lyrics need from the world renderer of a Minecraft version: the camera / player,
 * a block ray cast, and a pose stack to draw text (and effect glyphs) in world space.
 * Positions given to {@link #translate} are relative to the camera.
 */
public interface World3D {

    double camX();

    double camY();

    double camZ();

    /** Player eye position (interpolated). */
    double eyeX();

    double eyeY();

    double eyeZ();

    /** Player yaw / pitch in degrees (interpolated). */
    float yaw();

    float pitch();

    /** Camera yaw / pitch (differs from the player's in third person). */
    float camYaw();

    float camPitch();

    /** Distance to the first solid block along the segment, or -1 when nothing is hit. */
    double raycast(double x0, double y0, double z0, double x1, double y1, double z1);

    void push();

    void pop();

    void translate(double x, double y, double z);

    void rotateY(float degrees);

    void rotateX(float degrees);

    void rotateZ(float degrees);

    void scale(float x, float y, float z);

    /** Draws text at (x, y) in the current local plane (fullbright). */
    void text(String s, float x, float y, int argb, UiFont font, boolean seeThrough);

    float width(String s, UiFont font);

    /**
     * Additive, vertex-coloured quad in the current local plane (z = 0), used for glows, rays and
     * sparkles: colours fade smoothly between vertices with no texture cut-off.
     */
    void quad(float x0, float y0, int c0, float x1, float y1, int c1, float x2, float y2, int c2, float x3, float y3, int c3);
}
