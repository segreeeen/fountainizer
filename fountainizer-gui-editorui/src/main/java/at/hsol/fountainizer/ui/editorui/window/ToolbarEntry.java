package at.hsol.fountainizer.ui.editorui.window;

import javafx.scene.Node;

import java.util.function.Supplier;

/** An entry of the toolbar of the windows (spec, 4.31), as it is kept in {@link Extensions}. */
public sealed interface ToolbarEntry {

    /** A line between buttons of one block. Between two blocks the line comes by itself. */
    ToolbarEntry SEPARATOR = new Separator();

    /**
     * A button for an action. It is pressed while the action shows its state as on
     * ({@link WindowAction#state(EditorWindow)}). Its tooltip is the tip of the action with its shortcut.
     *
     * @param text       on the button; with a symbol only in its tooltip
     * @param styleClass an extra style class for the button, or null
     * @param symbol     makes the symbol on the button, for each window anew; null for a button with its text
     */
    record ActionButton(WindowAction action, String text, String styleClass, Supplier<Node> symbol)
            implements ToolbarEntry {

        /** A button with its text. */
        public ActionButton(WindowAction action, String text, String styleClass) {
            this(action, text, styleClass, null);
        }
    }

    /** A line; use {@link #SEPARATOR}. */
    record Separator() implements ToolbarEntry {
    }
}
