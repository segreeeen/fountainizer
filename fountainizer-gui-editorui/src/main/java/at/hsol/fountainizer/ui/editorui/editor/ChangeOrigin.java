package at.hsol.fountainizer.ui.editorui.editor;

/** Where a change of the text came from (plugin spec, 8.3). */
public enum ChangeOrigin {
    /** The keyboard, pasting, the toolbar, the editor's own actions such as renaming a character. */
    TYPED,
    /** Undo. */
    UNDO,
    /** Redo. */
    REDO,
    /** A plugin, through its script handle. */
    PLUGIN,
    /** Changes from elsewhere that a plugin brings in, such as those of other people in a shared session. */
    REMOTE,
    /** The whole text replaced without history, such as when a file is opened. */
    LOAD
}
