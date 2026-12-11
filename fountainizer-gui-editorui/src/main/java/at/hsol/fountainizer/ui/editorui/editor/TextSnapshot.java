package at.hsol.fountainizer.ui.editorui.editor;

/**
 * The text of an editor with its version, cursor and selection at one moment, read together so that they fit each
 * other (plugin spec, 8.1). The editor makes a new one after every change and every move of the cursor; it can be
 * read from any thread.
 *
 * @param selectionStart equal to {@code selectionEnd} without a selection
 */
public record TextSnapshot(String text, long version, int cursor, int selectionStart, int selectionEnd) {
}
