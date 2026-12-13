package at.felixb.fountainizer.plugin.component;

import at.felixb.fountainizer.plugin.Variable;

import java.util.Objects;

/**
 * A field for the path of a folder, with a button that opens the folder chooser of the system. It shows
 * {@code path} and writes the path typed or chosen into it, as text.
 */
public final class FolderField implements Component {

    private final Variable<String> path;

    private FolderField(Variable<String> path) {
        this.path = path;
    }

    /** A field for the path of a folder, with a button that opens a dialog to choose one. */
    public static FolderField of(Variable<String> path) {
        return new FolderField(Objects.requireNonNull(path));
    }

    /** The path; null is shown as an empty field. */
    public Variable<String> path() {
        return path;
    }
}
