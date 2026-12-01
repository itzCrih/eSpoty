package it.itzcrih.espoty.ui.screen;

import it.itzcrih.espoty.ui.gfx.Tex;
import it.itzcrih.espoty.ui.widget.Ui;

/** A page of the hub. */
public interface Page {
    String name();

    String subtitle();

    Tex icon();

    /**
     * Draws the page content at (x, y) with width w; h is the visible height.
     * @return the content height (used for scrolling when {@link #scrolls()})
     */
    float draw(HubScreen hub, Ui ui, float x, float y, float w, float h);

    default boolean scrolls() {
        return true;
    }

    default void onShow() {}
}
