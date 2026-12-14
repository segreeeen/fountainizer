package at.felixb.fountainizer.ui.editorui.print;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.ui.editorui.print.ExportSettings;
import at.felixb.fountainizer.ui.editorui.settings.EditorSettings;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The export options are remembered, reach the printers, and leave the other settings alone. */
class ExportSettingsTest {

    @TempDir
    Path directory;

    @Test
    void readBackAsSaved() {
        Path file = directory.resolve("settings.properties");
        ExportSettings settings = ExportSettings.of(false, true, java.util.Set.of("radio/scenes"),
                ScriptOptions.DEFAULTS, false);
        settings.save(file);
        assertEquals(settings, ExportSettings.load(file));
    }

    @Test
    void theOptionsOfTheScriptAreNotRemembered() {
        Path file = directory.resolve("settings.properties");
        ExportSettings.of(true, false, ScriptOptions.DEFAULTS.withMarks(java.util.Map.of("ANNA", MarkColours.PALETTE.get(0)), false), true).save(file);
        assertEquals(ScriptOptions.DEFAULTS, ExportSettings.load(file).scriptOptions());
    }

    @Test
    void theChosenFormatsOfPluginsAreRemembered() {
        Path file = directory.resolve("settings.properties");
        ExportSettings settings = ExportSettings.of(true, false, java.util.Set.of("radio/scenes", "at.x/fdx"),
                ScriptOptions.DEFAULTS, true);
        settings.save(file);
        assertEquals(java.util.Set.of("at.x/fdx", "radio/scenes"), ExportSettings.load(file).formats());
    }

    @Test
    void defaultsWithoutAFile() {
        assertEquals(ExportSettings.defaults(), ExportSettings.load(directory.resolve("settings.properties")));
    }

    @Test
    void otherSettingsStay() throws IOException {
        Path file = Files.writeString(directory.resolve("settings.properties"), "backup.keepDays=7\n");
        ExportSettings.defaults().save(file);
        assertEquals(7, EditorSettings.load(file).keepVersions().toDays());
    }

    @Test
    void theMarkedCharactersReachThePrinter() {
        java.util.Map<String, at.felixb.fountainizer.core.api.types.Rgb> marks = new java.util.LinkedHashMap<>();
        marks.put("ANNA", MarkColours.PALETTE.get(0));
        marks.put("BEN", MarkColours.PALETTE.get(1));
        var options = ExportSettings.of(true, false, ScriptOptions.DEFAULTS.withMarks(marks, false), false)
                .toPdfOptions();
        assertEquals(marks, options.highlightedCharacters());
        assertEquals("ANNA", options.getCustomCharacter(), "the first, for formats that know only one");
        assertTrue(ExportSettings.defaults().toPdfOptions().highlightedCharacters().isEmpty());
    }
}
