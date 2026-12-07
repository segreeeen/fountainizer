package at.hsol.fountainizer.ui.editorui;

import java.nio.file.Path;

/** The folder where the editor keeps its own files: {@code ~/.fountainizer}. */
final class EditorHome {

    private EditorHome() {
    }

    static Path directory() {
        return Path.of(System.getProperty("user.home"), ".fountainizer");
    }

    static Path recentFiles() {
        return directory().resolve("recent-files.txt");
    }

    static Path settings() {
        return directory().resolve("settings.properties");
    }

    static Path session() {
        return directory().resolve("session.properties");
    }
}
