package at.felixb.fountainizer.ui.simplegui;

import at.felixb.fountainizer.core.api.Options;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConverterTest {
    private static final String SCRIPT = """
            Title: Test

            INT. HOUSE - DAY

            ALICE
            Hello.

            @McCLANE
            Yippie ki-yay.

            ALICE
            Bye.
            """;

    private static Path script(Path dir) throws IOException {
        Path p = dir.resolve("my script.fountain");
        Files.writeString(p, SCRIPT);
        return p;
    }

    @Test
    void outputBaseDropsTheExtension() {
        assertEquals(Path.of("/a/bigfish"), Converter.outputBase(Path.of("/a/bigfish.fountain")));
        assertEquals(Path.of("/a/notes.v2"), Converter.outputBase(Path.of("/a/notes.v2.txt")));
        assertEquals(Path.of("/a/README"), Converter.outputBase(Path.of("/a/README")));
    }

    @Test
    void outputsFollowTheCheckedFormats() {
        Path base = Path.of("/a/x");
        GuiSettings both = new GuiSettings(true, true, true, true, null, true, true, false, "");
        assertEquals(List.of(Path.of("/a/x.pdf"), Path.of("/a/x.html")), Converter.outputs(base, both));
        GuiSettings htmlOnly = new GuiSettings(false, true, true, true, null, true, true, false, "");
        assertEquals(List.of(Path.of("/a/x.html")), Converter.outputs(base, htmlOnly));
    }

    @Test
    void charactersAsWritten(@TempDir Path dir) throws IOException {
        assertEquals(List.of("ALICE", "McCLANE"), Converter.characters(script(dir)));
    }

    @Test
    void writesPdfAndHtml(@TempDir Path dir) throws IOException {
        Path base = Converter.outputBase(script(dir));
        GuiSettings s = new GuiSettings(true, true, true, true, Options.SortMode.BY_TAKE_COUNT, true, true,
                true, "ALICE");
        Converter.Result r = Converter.convert(script(dir), base, s);

        assertEquals(List.of(dir.resolve("my script.pdf"), dir.resolve("my script.html")), r.written());
        assertTrue(Files.readString(dir.resolve("my script.pdf"), java.nio.charset.StandardCharsets.ISO_8859_1)
                .startsWith("%PDF"));
        assertTrue(Files.readString(dir.resolve("my script.html")).contains("McCLANE"));
        assertEquals(2, r.characters());
        assertEquals(1, r.scenes());
    }

    @Test
    void onlyCheckedFormatsAreWritten(@TempDir Path dir) throws IOException {
        Path base = Converter.outputBase(script(dir));
        Converter.convert(script(dir), base, new GuiSettings(false, true, true, true, null, true, true, false, ""));
        assertFalse(Files.exists(dir.resolve("my script.pdf")));
        assertTrue(Files.exists(dir.resolve("my script.html")));
    }

    @Test
    void noFormatIsAnError(@TempDir Path dir) throws IOException {
        Path s = script(dir);
        assertThrows(IllegalArgumentException.class, () -> Converter.convert(s, Converter.outputBase(s),
                new GuiSettings(false, false, true, true, null, true, true, false, "")));
    }
}
