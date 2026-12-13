package at.felixb.fountainizer.ui.editorui.editor;

/**
 * What else to do when a step is undone, and when it is done again, besides the text: the details of the characters
 * go with renaming and merging them.
 */
public record UndoHook(Runnable undone, Runnable redone) {
}
