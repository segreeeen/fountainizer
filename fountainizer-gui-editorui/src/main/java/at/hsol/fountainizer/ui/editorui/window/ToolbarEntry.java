package at.hsol.fountainizer.ui.editorui.window;

/** An entry of the toolbar of the windows (spec, 4.31), as it is kept in {@link Extensions}. */
public sealed interface ToolbarEntry {

    /** A line between buttons of one block. Between two blocks the line comes by itself. */
    ToolbarEntry SEPARATOR = new Separator();

    /**
     * A button for an action. It is pressed while the action shows its state as on
     * ({@link WindowAction#state(EditorWindow)}). Its tooltip is the tip of the action with its shortcut.
     *
     * @param text       on the button
     * @param styleClass an extra style class for the button, or null
     */
    record ActionButton(WindowAction action, String text, String styleClass) implements ToolbarEntry {
    }

    /** A line; use {@link #SEPARATOR}. */
    record Separator() implements ToolbarEntry {
    }
}
