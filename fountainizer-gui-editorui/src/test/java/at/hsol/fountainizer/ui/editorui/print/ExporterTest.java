package at.hsol.fountainizer.ui.editorui.print;

import at.hsol.fountainizer.ui.editorui.print.ExportSettings;
import at.hsol.fountainizer.ui.editorui.print.Exporter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** An export writes the chosen formats next to the base name, from the text of the editor. */
class ExporterTest {

    private static final String SCRIPT = """
            Title: Test

            INT. HAUS - TAG

            ANNA
            Hallo.
            """;

    @TempDir
    Path directory;

    @Test
    void namesComeFromTheScript() {
        assertEquals(Path.of("/s/bigfish"), Exporter.outputBase(Path.of("/s/bigfish.fountain")));
        assertEquals(Path.of("/s/notes"), Exporter.outputBase(Path.of("/s/notes")));
        assertEquals(Path.of("/s/out"), Exporter.withoutOutputExtension(Path.of("/s/out.pdf")));
    }

    @Test
    void bothFormatsAreWritten() throws Exception {
        Path base = directory.resolve("test");
        ExportSettings settings = new ExportSettings(true, true, true, true, null, true, true, "ANNA", false);

        List<Path> written = Exporter.export(SCRIPT, base, settings);

        assertEquals(List.of(directory.resolve("test.pdf"), directory.resolve("test.html")), written);
        assertTrue(Files.readString(directory.resolve("test.pdf"), java.nio.charset.StandardCharsets.ISO_8859_1)
                .startsWith("%PDF"));
        assertTrue(Files.readString(directory.resolve("test.html")).contains("Hallo."));
    }

    @Test
    void onlyTheChosenFormat() {
        ExportSettings htmlOnly = new ExportSettings(false, true, true, true, null, true, true, "", false);
        assertEquals(List.of(directory.resolve("x.html")), Exporter.outputs(directory.resolve("x"), htmlOnly));
    }
}
