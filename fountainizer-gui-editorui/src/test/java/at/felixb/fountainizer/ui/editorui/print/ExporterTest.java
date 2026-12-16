package at.felixb.fountainizer.ui.editorui.print;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.ui.editorui.print.ExportSettings;
import at.felixb.fountainizer.ui.editorui.print.Exporter;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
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
        ExportSettings settings = ExportSettings.of(true, true, new ScriptOptions(true, true, null, true, true, "ANNA"), false);

        List<Path> written = Exporter.export(SCRIPT, base, settings, null).written();

        assertEquals(List.of(directory.resolve("test.pdf"), directory.resolve("test.html")), written);
        assertTrue(Files.readString(directory.resolve("test.pdf"), java.nio.charset.StandardCharsets.ISO_8859_1)
                .startsWith("%PDF"));
        assertTrue(Files.readString(directory.resolve("test.html")).contains("Hallo."));
    }

    @Test
    void onlyTheChosenFormat() {
        ExportSettings htmlOnly = ExportSettings.of(false, true, new ScriptOptions(true, true, null, true, true, ""), false);
        assertEquals(List.of(directory.resolve("x.html")), Exporter.outputs(directory.resolve("x"), htmlOnly));
    }

    /** A format of a plugin that writes the scene headings, and what it was given. */
    private static PluginFormat scenes(List<Options> given) {
        return new PluginFormat("radio/scenes", "Szenen", "txt", "Radio", (parsed, options) -> {
            given.add(options);
            StringBuilder text = new StringBuilder();
            parsed.content().forEach(line -> {
                if (line.getLineType() == at.felixb.fountainizer.core.api.types.LineType.HEADING) {
                    text.append(line.getText()).append('\n');
                }
            });
            return text.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
        });
    }

    private static final PluginFormat BROKEN = new PluginFormat("radio/broken", "Kaputt", "bad", "Radio",
            (parsed, options) -> {
                throw new java.io.IOException("kaputt");
            });

    @Test
    void aFormatOfAPluginWritesItsFileWithTheOptionsOfTheExport() throws Exception {
        List<Options> given = new java.util.ArrayList<>();
        ExportSettings settings = ExportSettings.of(false, false, new ScriptOptions(false, true, null, true, true, "ANNA"), false);
        Exporter.Result result = Exporter.export(SCRIPT, directory.resolve("test"), settings, null,
                List.of(scenes(given)));
        assertEquals(List.of(directory.resolve("test.txt")), result.written());
        assertEquals("INT. HAUS - TAG\n", Files.readString(directory.resolve("test.txt")));
        assertEquals(List.of(false, List.of("ANNA")), List.of(given.getFirst().printTitlePage(),
                List.copyOf(given.getFirst().highlightedCharacters().keySet())));
    }

    @Test
    void aFormatThatFailsLeavesNoFileAndTheOthersAreWritten() throws Exception {
        ExportSettings settings = ExportSettings.of(false, true, new ScriptOptions(true, true, null, true, true, ""), false);
        Exporter.Result result = Exporter.export(SCRIPT, directory.resolve("test"), settings, null,
                List.of(BROKEN, scenes(new java.util.ArrayList<>())));
        assertEquals(List.of(directory.resolve("test.html"), directory.resolve("test.txt")), result.written());
        assertEquals(1, result.failures().size());
        assertEquals("kaputt", result.failures().getFirst().error().getMessage());
        try (var files = Files.list(directory)) {
            assertEquals(List.of("test.html", "test.txt"), files.map(file -> file.getFileName().toString())
                    .sorted().toList(), "no half file and no part left");
        }
    }

    @Test
    void twoFormatsMayNotWriteTheSameFile() {
        PluginFormat html = new PluginFormat("radio/html", "Radio-HTML", "HTML", "Radio",
                (parsed, options) -> new byte[0]);
        ExportSettings settings = ExportSettings.of(true, true, new ScriptOptions(true, true, null, true, true, ""), false);
        List<Path> outputs = Exporter.outputs(directory.resolve("x"), settings, List.of(html));
        assertEquals(List.of(directory.resolve("x.HTML")), Exporter.sameFiles(outputs));
        assertThrows(IllegalArgumentException.class,
                () -> Exporter.export(SCRIPT, directory.resolve("x"), settings, null, List.of(html)));
        assertEquals(List.of(), Exporter.sameFiles(Exporter.outputs(directory.resolve("x"), settings, List.of())));
    }

    @Test
    void onlyTheFormatsOfPluginsThatAreThereAreWritten() {
        PluginFormats formats = new PluginFormats();
        var added = formats.add(scenes(new java.util.ArrayList<>()));
        assertThrows(IllegalArgumentException.class, () -> formats.add(scenes(new java.util.ArrayList<>())));
        assertEquals(List.of("radio/scenes"), formats.of(java.util.Set.of("radio/scenes", "gone/fdx")).stream()
                .map(PluginFormat::key).toList());
        added.close();
        assertEquals(List.of(), formats.all());
    }

    @Test
    void aScriptForEachMarkedCharacterWithOnlyThatOneMarked() throws Exception {
        java.util.Map<String, at.felixb.fountainizer.core.api.types.Rgb> marks = new java.util.LinkedHashMap<>();
        marks.put("ANNA", MarkColours.PALETTE.get(0));
        marks.put("YOUNG BEN", MarkColours.PALETTE.get(1));
        ScriptOptions options = new ScriptOptions(true, true, null, true, true, "").withMarks(marks, true);
        ExportSettings settings = ExportSettings.of(false, true, options, false);
        List<Path> expected = List.of(directory.resolve("test (ANNA).html"), directory.resolve("test (YOUNG_BEN).html"));
        assertEquals(expected, Exporter.outputs(directory.resolve("test"), settings));

        assertEquals(expected, Exporter.export(SCRIPT, directory.resolve("test"), settings, null).written());
        String anna = Files.readString(expected.get(0));
        assertTrue(anna.contains("background-color: #fff59d"), anna);
        assertFalse(anna.contains("background-color: #c5e1a5"), anna);
        assertTrue(Exporter.perCharacter(settings));
        assertFalse(Exporter.perCharacter(ExportSettings.of(false, true, options.withMarks(marks, false), false)));
    }

    @Test
    void whatFileNamesDoNotAllowBecomesAnUnderscore() {
        assertEquals("YOUNG_EDWARD", Exporter.inFileName("YOUNG EDWARD"));
        assertEquals("A_B_C_D_E_F_G_H_I", Exporter.inFileName("A/B\\C:D*E?F\"G<H>I"));
    }
}
