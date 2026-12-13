package at.felixb.fountainizer.plugin.script;

import java.util.Objects;

/**
 * The text of a script with its cursor and selection at one moment, read together so that they fit each other.
 * The version counts every change of the text; positions given to the editor name it.
 */
public record Snapshot(String text, Selection selection) {

    public Snapshot {
        Objects.requireNonNull(text);
        Objects.requireNonNull(selection);
    }

    /** The version of the text. */
    public long version() {
        return selection.version();
    }

    /** The position of the cursor. */
    public int cursor() {
        return selection.cursor();
    }
}
