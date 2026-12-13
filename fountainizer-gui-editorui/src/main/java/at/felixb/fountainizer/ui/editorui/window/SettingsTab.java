package at.felixb.fountainizer.ui.editorui.window;

import javafx.scene.Node;

import java.util.Objects;
import java.util.function.Function;

/**
 * A tab of a plugin in the editor's settings, kept in {@link Extensions}. The settings are opened
 * from a window, so each time they open, the tab makes its page for that window.
 *
 * @param name on the tab
 * @param make makes the page each time the settings open
 */
public record SettingsTab(String name, Function<EditorWindow, Page> make) {

    /** The page of a tab while the settings are open. */
    public interface Page {

        Node node();

        /** OK or Apply: what was entered on the page is used. */
        void commit();

        /** Whether something entered on the page differs from what is used, so that {@link #commit()} changes it. */
        boolean changed();

        /** The settings are closed, with OK or not: what follows values stops. */
        void dispose();
    }

    public SettingsTab {
        Objects.requireNonNull(name);
        Objects.requireNonNull(make);
    }
}
