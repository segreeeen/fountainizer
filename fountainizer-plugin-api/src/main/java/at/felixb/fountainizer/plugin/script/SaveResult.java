package at.felixb.fountainizer.plugin.script;

/** What a {@link DocumentSource} did when the user saved its script. */
public enum SaveResult {
    /** The source has the text now: the script counts as saved. */
    DONE,
    /**
     * The source does not save it: the editor asks for a file and writes an independent copy there. The tab stays the
     * script of the source; the file has nothing more to do with it.
     */
    SAVE_AS
}
