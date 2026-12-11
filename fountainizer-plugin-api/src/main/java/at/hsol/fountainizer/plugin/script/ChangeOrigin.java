package at.hsol.fountainizer.plugin.script;

/** Where a change of the text came from (spec 8.3). */
public enum ChangeOrigin {
    /** The keyboard, pasting, the toolbar and the editor's own actions, such as renaming a character. */
    TYPED,
    /** Undo. */
    UNDO,
    /** Redo. */
    REDO,
    /** A plugin, with {@link ScriptHandle#edit} or {@link ScriptHandle#insertAtCursor}. */
    PLUGIN,
    /** Changes from elsewhere, brought in by a plugin with {@link ScriptHandle#applyRemote}. */
    REMOTE,
    /** The whole text replaced without history: a file opened, or {@link ScriptHandle#replaceAll}. */
    LOAD
}
