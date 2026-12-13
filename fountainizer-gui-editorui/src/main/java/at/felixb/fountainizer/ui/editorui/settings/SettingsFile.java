package at.felixb.fountainizer.ui.editorui.settings;

import at.felixb.fountainizer.ui.editorui.print.ExportSettings;
import at.felixb.fountainizer.ui.editorui.settings.EditorSettings;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.Properties;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * {@code ~/.fountainizer/settings.properties}, shared by several kinds of settings ({@link EditorSettings},
 * {@link ExportSettings}): each one changes only its own entries and leaves the others as they are.
 */
public final class SettingsFile {

    private SettingsFile() {
    }

    /** The entries in {@code file}; none if there is no file. */
    public static Properties read(Path file) throws IOException {
        Properties properties = new Properties();
        if (Files.exists(file)) {
            try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                properties.load(reader);
            }
        }
        return properties;
    }

    /** Sets {@code entries} in {@code file}, keeping all others; replaces the file as a whole. */
    public static void update(Path file, Map<String, String> entries) {
        change(file, properties -> properties.putAll(entries));
    }

    /** Removes the entries whose key {@code remove} accepts, keeping all others; replaces the file as a whole. */
    public static void removeIf(Path file, Predicate<String> remove) {
        change(file, properties -> properties.stringPropertyNames().stream().filter(remove)
                .forEach(properties::remove));
    }

    /**
     * Removes the entries whose key {@code remove} accepts and sets {@code entries}, keeping all others; in a single
     * write, so the file never holds one change without the other.
     */
    public static void replace(Path file, Predicate<String> remove, Map<String, String> entries) {
        change(file, properties -> {
            properties.stringPropertyNames().stream().filter(remove).forEach(properties::remove);
            properties.putAll(entries);
        });
    }

    private static void change(Path file, Consumer<Properties> change) {
        try {
            Properties properties = read(file);
            change.accept(properties);
            Files.createDirectories(file.getParent());
            Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
            try (Writer writer = Files.newBufferedWriter(temporary, StandardCharsets.UTF_8)) {
                properties.store(writer, "Fountainizer editor settings");
            }
            Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
