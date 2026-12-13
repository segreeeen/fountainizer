package at.felixb.fountainizer.ui.editorui.settings;

import at.felixb.fountainizer.ui.editorui.common.MessageKey;
import at.felixb.fountainizer.ui.editorui.settings.EditorHome;
import at.felixb.fountainizer.ui.editorui.settings.SettingsFile;

import java.io.IOException;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;

/**
 * The settings of the editor, kept in {@code ~/.fountainizer/settings.properties}. Anything missing or not
 * readable there has its default.
 *
 * @param backupDirectory where backups go
 * @param autosave        whether the file itself is saved along with every backup
 * @param editsPerVersion after how many edits a backup is kept as a version
 * @param keepVersions    how long versions and backups are kept; null: for ever, nothing is deleted
 * @param restoreSession  whether the last session is restored at the start
 * @param screenplayLayout whether the editor indents the script like the print
 * @param linesBelowCursor how many lines the editor keeps free below the cursor; 0: none
 * @param askPropertiesOnNew whether a new script starts with the dialog of the script properties
 * @param scrollTogether  whether editor and HTML preview scroll together
 * @param suggestCharacters whether the editor opens the list of the characters in a new paragraph
 * @param lookForUpdates  whether the editor looks for newer versions of itself
 * @param offerSnapshots  whether it offers snapshots too, not only releases
 */
public record EditorSettings(Path backupDirectory, boolean autosave, int editsPerVersion, Duration keepVersions,
                      RestoreSession restoreSession, boolean screenplayLayout, int linesBelowCursor,
                      boolean askPropertiesOnNew, boolean scrollTogether, boolean suggestCharacters,
                      boolean lookForUpdates, boolean offerSnapshots) {

    /**
     * Editor and preview scroll together, characters are suggested in new paragraphs, and newer releases are offered,
     * as by default.
     */
    EditorSettings(Path backupDirectory, boolean autosave, int editsPerVersion, Duration keepVersions,
                   RestoreSession restoreSession, boolean screenplayLayout, int linesBelowCursor,
                   boolean askPropertiesOnNew) {
        this(backupDirectory, autosave, editsPerVersion, keepVersions, restoreSession, screenplayLayout,
                linesBelowCursor, askPropertiesOnNew, true, true, true, false);
    }

    /** Whether the last session is restored at the start. */
    public enum RestoreSession {
        /** The user is asked every time. */
        ASK(MessageKey.SETTINGS_RESTORE_SESSION_ASK),
        ALWAYS(MessageKey.SETTINGS_RESTORE_SESSION_ALWAYS),
        NEVER(MessageKey.SETTINGS_RESTORE_SESSION_NEVER);

        private final MessageKey messageKey;

        RestoreSession(MessageKey messageKey) {
            this.messageKey = messageKey;
        }

        public MessageKey messageKey() {
            return messageKey;
        }
    }

    static final int DEFAULT_EDITS_PER_VERSION = 1000;
    public static final int DEFAULT_LINES_BELOW_CURSOR = 10;
    static final int MAX_LINES_BELOW_CURSOR = 50;
    /** Written for {@link #keepVersions()} when versions are kept for ever. */
    private static final String FOR_EVER = "never";

    private static final System.Logger LOG = System.getLogger(EditorSettings.class.getName());
    private static final String BACKUP_DIRECTORY = "backup.directory";
    private static final String AUTOSAVE = "backup.autosave";
    private static final String EDITS_PER_VERSION = "backup.editsPerVersion";
    private static final String KEEP_DAYS = "backup.keepDays";
    private static final String RESTORE_SESSION = "session.restore";
    private static final String SCREENPLAY_LAYOUT = "editor.screenplayLayout";
    private static final String LINES_BELOW_CURSOR = "editor.linesBelowCursor";
    private static final String ASK_PROPERTIES_ON_NEW = "editor.askPropertiesOnNew";
    private static final String SCROLL_TOGETHER = "editor.scrollWithPreview";
    private static final String SUGGEST_CHARACTERS = "editor.suggestCharacters";
    private static final String LOOK_FOR_UPDATES = "update.look";
    private static final String OFFER_SNAPSHOTS = "update.snapshots";

    static EditorSettings defaults() {
        return new EditorSettings(EditorHome.directory().resolve("backups"), false, DEFAULT_EDITS_PER_VERSION,
                null, RestoreSession.ASK, true, DEFAULT_LINES_BELOW_CURSOR, true);
    }

    /** The settings in {@code file}; the defaults if there is none. */
    public static EditorSettings load(Path file) {
        EditorSettings defaults = defaults();
        Properties properties;
        try {
            properties = SettingsFile.read(file);
        } catch (IOException e) {
            LOG.log(System.Logger.Level.WARNING, "The settings could not be read from " + file, e);
            return defaults;
        }
        return new EditorSettings(
                path(properties.getProperty(BACKUP_DIRECTORY), defaults.backupDirectory()),
                Boolean.parseBoolean(properties.getProperty(AUTOSAVE, Boolean.toString(defaults.autosave()))),
                positive(properties.getProperty(EDITS_PER_VERSION), defaults.editsPerVersion()),
                keepVersions(properties.getProperty(KEEP_DAYS), defaults.keepVersions()),
                restoreSession(properties.getProperty(RESTORE_SESSION), defaults.restoreSession()),
                Boolean.parseBoolean(properties.getProperty(SCREENPLAY_LAYOUT,
                        Boolean.toString(defaults.screenplayLayout()))),
                linesBelowCursor(properties.getProperty(LINES_BELOW_CURSOR), defaults.linesBelowCursor()),
                Boolean.parseBoolean(properties.getProperty(ASK_PROPERTIES_ON_NEW,
                        Boolean.toString(defaults.askPropertiesOnNew()))),
                Boolean.parseBoolean(properties.getProperty(SCROLL_TOGETHER,
                        Boolean.toString(defaults.scrollTogether()))),
                Boolean.parseBoolean(properties.getProperty(SUGGEST_CHARACTERS,
                        Boolean.toString(defaults.suggestCharacters()))),
                Boolean.parseBoolean(properties.getProperty(LOOK_FOR_UPDATES,
                        Boolean.toString(defaults.lookForUpdates()))),
                Boolean.parseBoolean(properties.getProperty(OFFER_SNAPSHOTS,
                        Boolean.toString(defaults.offerSnapshots()))));
    }

    public EditorSettings withRestoreSession(RestoreSession answer) {
        return new EditorSettings(backupDirectory, autosave, editsPerVersion, keepVersions, answer,
                screenplayLayout, linesBelowCursor, askPropertiesOnNew, scrollTogether, suggestCharacters,
                lookForUpdates, offerSnapshots);
    }

    /** Writes the settings to {@code file}; other entries there stay as they are. */
    public void save(Path file) {
        SettingsFile.update(file, Map.ofEntries(
                Map.entry(LOOK_FOR_UPDATES, Boolean.toString(lookForUpdates)),
                Map.entry(OFFER_SNAPSHOTS, Boolean.toString(offerSnapshots)),
                Map.entry(LINES_BELOW_CURSOR, Integer.toString(linesBelowCursor)),
                Map.entry(ASK_PROPERTIES_ON_NEW, Boolean.toString(askPropertiesOnNew)),
                Map.entry(SCROLL_TOGETHER, Boolean.toString(scrollTogether)),
                Map.entry(SUGGEST_CHARACTERS, Boolean.toString(suggestCharacters)),
                Map.entry(BACKUP_DIRECTORY, backupDirectory.toString()),
                Map.entry(AUTOSAVE, Boolean.toString(autosave)),
                Map.entry(EDITS_PER_VERSION, Integer.toString(editsPerVersion)),
                Map.entry(KEEP_DAYS, keepVersions == null ? FOR_EVER : Long.toString(keepVersions.toDays())),
                Map.entry(RESTORE_SESSION, restoreSession.name().toLowerCase(Locale.ROOT)),
                Map.entry(SCREENPLAY_LAYOUT, Boolean.toString(screenplayLayout))));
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

    /** {@code "never"} (deleted never) or a number of days. */
    private static Duration keepVersions(String value, Duration fallback) {
        if (value != null && value.strip().equals(FOR_EVER)) {
            return null;
        }
        int days = positive(value, 0);
        return days > 0 ? Duration.ofDays(days) : fallback;
    }

    private static int linesBelowCursor(String value, int fallback) {
        try {
            int number = Integer.parseInt(value == null ? "" : value.strip());
            return number >= 0 && number <= MAX_LINES_BELOW_CURSOR ? number : fallback;
        } catch (NumberFormatException e) {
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
