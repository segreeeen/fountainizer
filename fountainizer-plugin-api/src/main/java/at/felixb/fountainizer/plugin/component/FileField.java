package at.felixb.fountainizer.plugin.component;

import at.felixb.fountainizer.plugin.Variable;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * A field for the path of a file, with a button that opens the file chooser of the system. It shows
 * {@code path} and writes the path typed or chosen into it, as text.
 */
public final class FileField implements Component {

    private final Variable<String> path;
    private final String filterName;
    private final List<String> extensions;

    private FileField(Variable<String> path, String filterName, List<String> extensions) {
        this.path = Objects.requireNonNull(path);
        this.filterName = filterName;
        this.extensions = extensions;
    }

    /** A field for the path of a file, with a button that opens a dialog to choose one. */
    public static FileField of(Variable<String> path) {
        return new FileField(path, null, List.of());
    }

    /**
     * The same, with the chooser showing only files with these extensions, such as {@code withFilter("Models",
     * "bin", "gguf")}.
     *
     * @param name       what the files are, shown in the chooser
     * @param extensions without the dot
     * @throws IllegalArgumentException without extensions
     */
    public FileField withFilter(String name, String... extensions) {
        List<String> list = Components.listOf(extensions);
        if (list.isEmpty()) {
            throw new IllegalArgumentException("A filter needs at least one extension");
        }
        return new FileField(path, Objects.requireNonNull(name), list);
    }

    /** The path; null is shown as an empty field. */
    public Variable<String> path() {
        return path;
    }

    /** What the files of the filter are; empty without a filter. */
    public Optional<String> filterName() {
        return Optional.ofNullable(filterName);
    }

    /** The extensions of the filter, without the dot; empty without a filter. */
    public List<String> extensions() {
        return extensions;
    }
}
