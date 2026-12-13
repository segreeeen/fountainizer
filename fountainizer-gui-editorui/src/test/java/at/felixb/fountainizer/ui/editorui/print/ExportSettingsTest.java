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
        ExportSettings settings = new ExportSettings(false, true, false, true, Options.SortMode.BY_TAKE_COUNT,
                false, true, "McCLANE", false);
        settings.save(file);
        assertEquals(settings, ExportSettings.load(file));
    }

    @Test
    void theChosenFormatsOfPluginsAreRemembered() {
        Path file = directory.resolve("settings.properties");
        ExportSettings settings = ExportSettings.of(true, false, java.util.Set.of("radio/scenes", "at.x/fdx"),
                ScriptOptions.DEFAULTS, true);
        settings.save(file);
        assertEquals(java.util.Set.of("at.x/fdx", "radio/scenes"), ExportSettings.load(file).formats());
        assertEquals(settings.formats(), settings.withHighlightCharacter("ANNA").formats());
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
    void theHighlightedCharacterReachesThePrinter() {
        var options = ExportSettings.defaults().withHighlightCharacter("ANNA").toPdfOptions();
        assertTrue(options.customCharacterScript());
        assertEquals("ANNA", options.getCustomCharacter());
        assertFalse(ExportSettings.defaults().toPdfOptions().customCharacterScript());
    }
}
