package at.hsol.fountainizer.ui.editorui.settings;

import java.nio.file.Path;

/** The folder where the editor keeps its own files: {@code ~/.fountainizer}. */
public final class EditorHome {

    private EditorHome() {
    }

    static Path directory() {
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
