package at.hsol.fountainizer.ui.editorui;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Properties;

/**
 * The settings of the editor, kept in {@code ~/.fountainizer/settings.properties}. Anything missing or not
 * readable there has its default (spec, 4.7).
 *
 * @param backupDirectory where backups go
 * @param autosave        whether the file itself is saved along with every backup
 * @param editsPerVersion after how many edits a backup is kept as a version
 * @param keepVersions    how long versions and backups are kept
 */
record EditorSettings(Path backupDirectory, boolean autosave, int editsPerVersion, Duration keepVersions) {

    static final int DEFAULT_EDITS_PER_VERSION = 1000;
    static final Duration DEFAULT_KEEP_VERSIONS = Duration.ofDays(30);

    private static final System.Logger LOG = System.getLogger(EditorSettings.class.getName());
    private static final String BACKUP_DIRECTORY = "backup.directory";
    private static final String AUTOSAVE = "backup.autosave";
    private static final String EDITS_PER_VERSION = "backup.editsPerVersion";
    private static final String KEEP_DAYS = "backup.keepDays";

    static EditorSettings defaults() {
        return new EditorSettings(EditorHome.directory().resolve("backups"), false, DEFAULT_EDITS_PER_VERSION,
                DEFAULT_KEEP_VERSIONS);
    }

    /** The settings in {@code file}; the defaults if there is none. */
    static EditorSettings load(Path file) {
        EditorSettings defaults = defaults();
        if (!Files.exists(file)) {
            return defaults;
        }
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            properties.load(reader);
        } catch (IOException e) {
            LOG.log(System.Logger.Level.WARNING, "The settings could not be read from " + file, e);
            return defaults;
        }
        return new EditorSettings(
                path(properties.getProperty(BACKUP_DIRECTORY), defaults.backupDirectory()),
                Boolean.parseBoolean(properties.getProperty(AUTOSAVE, Boolean.toString(defaults.autosave()))),
                positive(properties.getProperty(EDITS_PER_VERSION), defaults.editsPerVersion()),
                Duration.ofDays(positive(properties.getProperty(KEEP_DAYS), (int) defaults.keepVersions().toDays())));
    }

    private static Path path(String value, Path fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        try {
            return Path.of(value.strip());
        } catch (InvalidPathException e) {
            LOG.log(System.Logger.Level.WARNING, "Not a folder: " + value, e);
            return fallback;
        }
    }

    private static int positive(String value, int fallback) {
        try {
            int number = Integer.parseInt(value == null ? "" : value.strip());
            return number > 0 ? number : fallback;
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
