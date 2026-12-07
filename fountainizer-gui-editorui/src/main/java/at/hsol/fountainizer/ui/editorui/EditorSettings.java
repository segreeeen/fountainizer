package at.hsol.fountainizer.ui.editorui;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Locale;
import java.util.Properties;

/**
 * The settings of the editor, kept in {@code ~/.fountainizer/settings.properties}. Anything missing or not
 * readable there has its default (spec, 4.7 and 4.8).
 *
 * @param backupDirectory where backups go
 * @param autosave        whether the file itself is saved along with every backup
 * @param editsPerVersion after how many edits a backup is kept as a version
 * @param keepVersions    how long versions and backups are kept
 * @param restoreSession  whether the last session is restored at the start
 */
record EditorSettings(Path backupDirectory, boolean autosave, int editsPerVersion, Duration keepVersions,
                      RestoreSession restoreSession) {

    /** Whether the last session is restored at the start. */
    enum RestoreSession {
        /** The user is asked every time. */
        ASK,
        ALWAYS,
        NEVER
    }

    static final int DEFAULT_EDITS_PER_VERSION = 1000;
    static final Duration DEFAULT_KEEP_VERSIONS = Duration.ofDays(30);

    private static final System.Logger LOG = System.getLogger(EditorSettings.class.getName());
    private static final String BACKUP_DIRECTORY = "backup.directory";
    private static final String AUTOSAVE = "backup.autosave";
    private static final String EDITS_PER_VERSION = "backup.editsPerVersion";
    private static final String KEEP_DAYS = "backup.keepDays";
    private static final String RESTORE_SESSION = "session.restore";

    static EditorSettings defaults() {
        return new EditorSettings(EditorHome.directory().resolve("backups"), false, DEFAULT_EDITS_PER_VERSION,
                DEFAULT_KEEP_VERSIONS, RestoreSession.ASK);
    }

    /** The settings in {@code file}; the defaults if there is none. */
    static EditorSettings load(Path file) {
        EditorSettings defaults = defaults();
        Properties properties;
        try {
            properties = read(file);
        } catch (IOException e) {
            LOG.log(System.Logger.Level.WARNING, "The settings could not be read from " + file, e);
            return defaults;
        }
        return new EditorSettings(
                path(properties.getProperty(BACKUP_DIRECTORY), defaults.backupDirectory()),
                Boolean.parseBoolean(properties.getProperty(AUTOSAVE, Boolean.toString(defaults.autosave()))),
                positive(properties.getProperty(EDITS_PER_VERSION), defaults.editsPerVersion()),
                Duration.ofDays(positive(properties.getProperty(KEEP_DAYS), (int) defaults.keepVersions().toDays())),
                restoreSession(properties.getProperty(RESTORE_SESSION), defaults.restoreSession()));
    }

    /**
     * Remembers the answer to "restore the last session?" for every start; the other settings in {@code file} stay
     * as they are.
     */
    static void saveRestoreSession(Path file, RestoreSession restoreSession) {
        try {
            Properties properties = read(file);
            properties.setProperty(RESTORE_SESSION, restoreSession.name().toLowerCase(Locale.ROOT));
            Files.createDirectories(file.getParent());
            try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
                properties.store(writer, "Fountainizer editor settings");
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** The properties in {@code file}; none if there is no file. */
    private static Properties read(Path file) throws IOException {
        Properties properties = new Properties();
        if (Files.exists(file)) {
            try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                properties.load(reader);
            }
        }
        return properties;
    }

    private static RestoreSession restoreSession(String value, RestoreSession fallback) {
        if (value == null) {
            return fallback;
        }
        try {
            return RestoreSession.valueOf(value.strip().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return fallback;
        }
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
