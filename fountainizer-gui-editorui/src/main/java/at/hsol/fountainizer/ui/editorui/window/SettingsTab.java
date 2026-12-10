package at.hsol.fountainizer.ui.editorui.window;

import javafx.scene.Node;

import java.util.Objects;
import java.util.function.Function;

/**
 * A tab of a plugin in the editor's settings (plugin spec, 7.5), kept in {@link Extensions}. The settings are opened
 * from a window, so each time they open, the tab makes its page for that window.
 *
 * @param name on the tab
 * @param make makes the page each time the settings open
 */
public record SettingsTab(String name, Function<EditorWindow, Page> make) {

    /** The page of a tab while the settings are open. */
    public interface Page {

        Node node();

        /** OK: what was entered on the page is used. */
        void commit();

        /** The settings are closed, with OK or not: what follows values stops. */
        void dispose();
    }

    public SettingsTab {
        Objects.requireNonNull(name);
        Objects.requireNonNull(make);
    }
}
