package at.hsol.fountainizer.ui.editorui.editor;

/** Where a position goes when text is inserted exactly there (plugin spec, 8.3; as in energa). */
public enum Gravity {
    /** It stays before the inserted text. */
    LEFT,
    /** It moves behind the inserted text. */
    RIGHT
}
