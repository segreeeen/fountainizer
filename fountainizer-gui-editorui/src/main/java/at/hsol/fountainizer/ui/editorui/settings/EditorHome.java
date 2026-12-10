package at.hsol.fountainizer.ui.editorui.settings;

import java.nio.file.Path;

/**
 * The folder where the editor keeps its own files: {@code ~/.fountainizer}, or the folder in the system property
 * {@value #HOME_PROPERTY}, such as when a plugin author starts the editor with {@code runFountainizer} (plugin spec,
 * 4.2).
 */
public final class EditorHome {

    private EditorHome() {
    }

    /** The system property that puts the editor's files elsewhere. */
    public static final String HOME_PROPERTY = "fountainizer.home";

    static Path directory() {
        String home = System.getProperty(HOME_PROPERTY);
        if (home != null && !home.isBlank()) {
            return Path.of(home).toAbsolutePath();
        }
        return Path.of(System.getProperty("user.home"), ".fountainizer");
    }

    public static Path recentFiles() {
        return directory().resolve("recent-files.txt");
    }

    public static Path settings() {
        return directory().resolve("settings.properties");
    }

    /** The installed plugins, one folder each (plugin spec, 4.3). */
    public static Path plugins() {
        return directory().resolve("plugins");
    }

    /** The data of the plugins, one folder each, kept when a plugin is updated (plugin spec, 4.3). */
    public static Path pluginData() {
        return directory().resolve("plugin-data");
    }

    /** The user's own color palettes, one file each. */
    public static Path palettes() {
        return directory().resolve("palettes");
    }

    public static Path session() {
        return directory().resolve("session.properties");
    }
}
