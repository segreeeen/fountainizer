package at.felixb.fountainizer.plugin.export;

import java.util.Objects;

/**
 * A format the export dialog offers besides PDF and HTML, with a check box of its own. The file it writes has the
 * name of the other files of the export and its own extension.
 */
public final class ExportFormat {

    private final String id;
    private final String name;
    private final String extension;
    private final ExportWriter writer;

    private ExportFormat(String id, String name, String extension, ExportWriter writer) {
        this.id = id;
        this.name = name;
        this.extension = extension;
        this.writer = writer;
    }

    /**
     * A format.
     *
     * @param id        tells it apart from the other formats of the plugin; the editor remembers by it whether the
     *                  user chose it last time. Letters, digits, dots, dashes and underscores.
     * @param name      the label of its check box, such as {@code Final Draft}
     * @param extension the extension of its file without the dot, such as {@code fdx}; letters and digits
     * @param writer    makes the content of the file; it runs in the background, not on the plugin's thread
     * @throws IllegalArgumentException if the id, the name or the extension is not as described
     */
    public static ExportFormat of(String id, String name, String extension, ExportWriter writer) {
        if (!Objects.requireNonNull(id).matches("[A-Za-z0-9._-]+")) {
            throw new IllegalArgumentException("The id of an export format is letters, digits, '.', '-' and '_': "
                    + id);
        }
        if (Objects.requireNonNull(name).isBlank()) {
            throw new IllegalArgumentException("An export format needs a name");
        }
        if (!Objects.requireNonNull(extension).matches("[A-Za-z0-9]+")) {
            throw new IllegalArgumentException("The extension of an export format is letters and digits, without "
                    + "the dot: " + extension);
        }
        return new ExportFormat(id, name.strip(), extension, Objects.requireNonNull(writer));
    }

    /** Unique among the formats of the plugin. */
    public String id() {
        return id;
    }

    /** The name in the menu "Export" and in the file dialog. */
    public String name() {
        return name;
    }

    /** The extension of the files, without the dot. */
    public String extension() {
        return extension;
    }

    /** What writes the file. */
    public ExportWriter writer() {
        return writer;
    }
}
