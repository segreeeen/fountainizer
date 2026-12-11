package at.hsol.fountainizer.ui.editorui.editor;

/**
 * What else to do when a step is undone, and when it is done again, besides the text: the details of the characters
 * go with renaming and merging them (spec, 4.36).
 */
public record UndoHook(Runnable undone, Runnable redone) {
}
