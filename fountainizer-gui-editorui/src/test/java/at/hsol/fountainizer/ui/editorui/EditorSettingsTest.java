package at.hsol.fountainizer.ui.editorui;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Settings from the file; the defaults of the spec for anything missing or wrong. */
class EditorSettingsTest {

    @TempDir
    Path directory;

    @Test
    void defaultsWithoutAFile() {
        EditorSettings settings = EditorSettings.load(directory.resolve("settings.properties"));
        assertEquals(EditorSettings.defaults(), settings);
        assertEquals(false, settings.autosave());
        assertEquals(1000, settings.editsPerVersion());
        assertEquals(Duration.ofDays(30), settings.keepVersions());
    }

    @Test
    void valuesFromTheFile() throws IOException {
        Path file = Files.writeString(directory.resolve("settings.properties"), """
                backup.directory=/somewhere/else
                backup.autosave=true
                backup.editsPerVersion=200
                backup.keepDays=7
                """);
        assertEquals(new EditorSettings(Path.of("/somewhere/else"), true, 200, Duration.ofDays(7)),
                EditorSettings.load(file));
    }

    @Test
    void wrongValuesGiveTheDefaults() throws IOException {
        Path file = Files.writeString(directory.resolve("settings.properties"), """
                backup.editsPerVersion=many
                backup.keepDays=-3
                """);
        EditorSettings settings = EditorSettings.load(file);
        assertEquals(1000, settings.editsPerVersion());
        assertEquals(Duration.ofDays(30), settings.keepVersions());
    }
}
