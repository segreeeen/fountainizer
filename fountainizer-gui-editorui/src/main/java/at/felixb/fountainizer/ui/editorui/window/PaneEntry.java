package at.felixb.fountainizer.ui.editorui.window;

import at.felixb.fountainizer.ui.editorui.dock.DockablePane;

import java.util.Objects;
import java.util.function.Function;

/**
 * A pane around the editor, such as the preview, kept in {@link Extensions}. Every window has its own
 * panes, so each window makes its own.
 *
 * @param id   as in the layout of a window ({@code DockLayout}); the pane made must have it too
 * @param make makes the pane for one window
 */
public record PaneEntry(String id, Function<EditorWindow, DockablePane> make) {

    public PaneEntry {
        Objects.requireNonNull(id);
        Objects.requireNonNull(make);
    }
}
