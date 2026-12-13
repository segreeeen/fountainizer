package at.felixb.fountainizer.ui.editorui.editor;

/** Where a change of the text came from. */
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
    LOAD,
    /**
     * What the editor writes into the script when it is saved, such as the plugins it uses: part of saving, so no
     * step of its own to undo; the steps before it stay.
     */
    SAVE,
    /**
     * Changes tried out, such as a character renamed while its new name is typed: no step to undo, and taken back as
     * a whole before they count ({@link ScriptEditor.Trial}).
     */
    TRIAL
}
