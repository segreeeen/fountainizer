package at.felixb.fountainizer.ui.editorui.script;

/** Whether a plugin that a script names in its options is there to read it. */
public enum PluginPresence {
    /** Installed and running. */
    RUNNING,
    /** Installed, but not running: switched off, failed in its start, or installed since the editor started. */
    NOT_RUNNING,
    /** Not installed. */
    NOT_INSTALLED
}
