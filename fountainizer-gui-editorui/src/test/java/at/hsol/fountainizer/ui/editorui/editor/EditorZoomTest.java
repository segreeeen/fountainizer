package at.hsol.fountainizer.ui.editorui.editor;

import at.hsol.fountainizer.ui.editorui.editor.EditorZoom;
import at.hsol.fountainizer.ui.editorui.settings.SettingsFile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The steps of the zoom and where it is kept (spec, 4.21). */
class EditorZoomTest {

    @Test
    void goesUpAndDownInSteps() {
        assertEquals(110, EditorZoom.larger(100));
        assertEquals(90, EditorZoom.smaller(100));
        assertEquals(125, EditorZoom.larger(113)); // between two steps: to the next one
        assertEquals(110, EditorZoom.smaller(113));
    }

    @Test
    void staysWithinTheSmallestAndTheLargestStep() {
        assertEquals(300, EditorZoom.larger(300));
        assertEquals(50, EditorZoom.smaller(50));
        assertEquals(300, EditorZoom.clamp(1000));
        assertEquals(50, EditorZoom.clamp(5));
    }

    @Test
    void isKeptInTheSettings(@TempDir Path directory) throws IOException {
        Path settings = directory.resolve("settings.properties");
        Files.writeString(settings, "editor.screenplayLayout=false\n");
        EditorZoom.save(settings, 150);
        assertEquals(150, EditorZoom.load(settings));
        assertEquals("false", SettingsFile.read(settings).getProperty("editor.screenplayLayout")); // others stay
    }

    @Test
    void isAHundredPercentWithoutSettingsOrWithAWrongValue(@TempDir Path directory) throws IOException {
        Path settings = directory.resolve("settings.properties");
        assertEquals(100, EditorZoom.load(settings));
        Files.writeString(settings, "editor.zoom=groß\n");
        assertEquals(100, EditorZoom.load(settings));
    }
}
