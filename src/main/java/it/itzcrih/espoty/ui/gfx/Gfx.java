package it.itzcrih.espoty.ui.gfx;

/**
 * The small drawing API all eSpoty UI is written against. Each Minecraft version family implements
 * it on top of its own GuiGraphics / PoseStack, so the whole design lives in version-independent code.
 * Coordinates are GUI pixels and may be fractional (transforms give sub-pixel placement).
 */
public interface Gfx {

    void push();

    void pop();

    void translate(float x, float y);

    void scale(float sx, float sy);

    /** Rotation around the current origin, in radians (clockwise on screen). */
    void rotate(float radians);

    /** Solid rectangle. */
    void fill(float x, float y, float w, float h, int argb);

    /** Vertical gradient rectangle. */
    void gradientV(float x, float y, float w, float h, int argbTop, int argbBottom);

    /**
     * Draws the region [u0,u1]x[v0,v1] (in texels) of a texture stretched over the rectangle,
     * multiplied by {@code argb}.
     */
    void blit(Tex tex, float x, float y, float w, float h, float u0, float v0, float u1, float v1, int argb);

    /** Text with its top-left corner at (x, y), in the font's natural size (9 px line height). */
    void text(String s, float x, float y, int argb, UiFont font, boolean shadow);

    float width(String s, UiFont font);

    /** Clips to the rectangle (in the current coordinates; rotation is ignored). Nested clips intersect. */
    void scissor(float x, float y, float w, float h);

    void endScissor();

    /** Starts a new layer: everything drawn afterwards is on top of everything drawn before (popups). */
    void layer();
}
