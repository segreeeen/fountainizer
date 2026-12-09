package at.hsol.fountainizer.ui.editorui.settings;

import at.hsol.fountainizer.ui.editorui.settings.EditorSettings;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
        assertNull(settings.keepVersions()); // kept for ever
        assertTrue(settings.screenplayLayout()); // spec 4.11: on by default
    }

    @Test
    void valuesFromTheFile() throws IOException {
        Path file = Files.writeString(directory.resolve("settings.properties"), """
                backup.directory=/somewhere/else
                backup.autosave=true
                backup.editsPerVersion=200
                backup.keepDays=7
                session.restore=always
                editor.screenplayLayout=false
                editor.linesBelowCursor=4
                editor.askPropertiesOnNew=false
                """);
        assertEquals(new EditorSettings(Path.of("/somewhere/else"), true, 200, Duration.ofDays(7),
                EditorSettings.RestoreSession.ALWAYS, false, 4, false), EditorSettings.load(file));
    }

    @Test
    void wrongValuesGiveTheDefaults() throws IOException {
        Path file = Files.writeString(directory.resolve("settings.properties"), """
                backup.editsPerVersion=many
                backup.keepDays=-3
                session.restore=sometimes
                editor.linesBelowCursor=99
                """);
        EditorSettings settings = EditorSettings.load(file);
        assertEquals(1000, settings.editsPerVersion());
        assertNull(settings.keepVersions());
        assertEquals(EditorSettings.RestoreSession.ASK, settings.restoreSession());
        assertEquals(10, settings.linesBelowCursor());
    }

    @Test
    void savedSettingsAreReadBack() {
        Path file = directory.resolve("settings.properties");
        EditorSettings settings = new EditorSettings(Path.of("/somewhere/else"), true, 200, Duration.ofDays(7),
                EditorSettings.RestoreSession.NEVER, false, 0, false);
        settings.save(file);
        assertEquals(settings, EditorSettings.load(file));
    }

    @Test
    void versionsKeptForEverAreReadBack() {
        Path file = directory.resolve("settings.properties");
        EditorSettings.defaults().save(file);
        assertNull(EditorSettings.load(file).keepVersions());
    }

    @Test
    void savingKeepsEntriesOfOthers() throws IOException {
        Path file = Files.writeString(directory.resolve("settings.properties"), "export.paper=A4\n");
        EditorSettings.defaults().withRestoreSession(EditorSettings.RestoreSession.ALWAYS).save(file);
        assertTrue(Files.readString(file).contains("export.paper=A4"));
        assertEquals(EditorSettings.RestoreSession.ALWAYS, EditorSettings.load(file).restoreSession());
    }
}
