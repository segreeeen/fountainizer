package at.hsol.fountainizer.plugin.ui;

import at.hsol.fountainizer.plugin.Registration;

/**
 * A pane of the plugin in the windows (spec 7.3). The user docks, floats and hides it like the editor's own panes;
 * the plugin can show and hide it too. Closing it takes the pane away.
 */
public interface PaneHandle extends Registration {

    /** Shows the pane in the window in front, where it was last. */
    void show();

    /** Hides the pane in the window in front; the menu "View" shows it again. */
    void hide();
}
