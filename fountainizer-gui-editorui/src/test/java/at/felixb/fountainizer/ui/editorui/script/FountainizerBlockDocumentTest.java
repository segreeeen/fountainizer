package at.felixb.fountainizer.ui.editorui.script;

import at.felixb.fountainizer.ui.editorui.extension.Register;
import at.felixb.fountainizer.ui.editorui.print.ScriptOptions;
import at.felixb.fountainizer.ui.editorui.theme.Palettes;
import at.felixb.fountainizer.ui.editorui.theme.Theme;

import javafx.application.Platform;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The options and plugins of a script live in the block at its end, which the editor does not show. */
class FountainizerBlockDocumentTest {

    private static final Path FILE = Path.of("radio.fountain");

    private ScriptDocument document;

    @BeforeAll
    static void startJavaFx() throws Exception {
        try {
            Platform.startup(() -> { });
        } catch (IllegalStateException e) {
            // started by another test
        }
        fx(() -> Theme.use(Palettes.builtIn().getFirst()));
    }

    @BeforeEach
    void open() throws Exception {
        document = fx(() -> new ScriptDocument(new Register<>(() -> { })));
    }

    @AfterEach
    void close() throws Exception {
        fx(() -> document.close());
    }

    @Test
    void optionsOnTheTitlePageOfAnOlderVersionMoveIntoTheBlockWithoutAChange() throws Exception {
        String old = "Title: Radio\nFountainizer: no title page, plugins at.a\n\nINT. STUDIO - DAY\n";
        fx(() -> document.load(FILE, old));

        assertEquals("Title: Radio\n\nINT. STUDIO - DAY\n", fx(document::editorText), "not in the editor");
        assertEquals(ScriptOptions.of(Map.of("Options", "no title page", "Plugins", "at.a")), fx(document::options));
        assertEquals("Title: Radio\n\nINT. STUDIO - DAY\n\n/* Fountainizer\nOptions: no title page\n"
                + "Plugins: at.a\n*/\n", fx(document::text), "saved in the block");
        assertFalse(fx(() -> document.tabTitle().getText()).startsWith("•"), "no change by itself");
    }

    @Test
    void newOptionsGoIntoTheBlockAndTheTextStaysAsItIs() throws Exception {
        String text = "Title: Radio\n\nINT. STUDIO - DAY\n";
        fx(() -> document.load(FILE, text));

        ScriptOptions options = ScriptOptions.of(Map.of("Options", "no take numbers, highlight JIM"));
        fx(() -> document.apply(document.properties().withOptions(options), false));

        assertEquals(text, fx(document::editorText));
        assertEquals(options, fx(document::options));
        assertTrue(fx(document::text).endsWith("/* Fountainizer\nOptions: no take numbers, mark JIM #fff59d\n*/\n"));
        assertEquals(options, fx(() -> document.properties().options()));
        assertTrue(fx(() -> document.tabTitle().getText()).startsWith("•"), "the script counts as changed");
    }

    @Test
    void savingKeepsThePluginsThatAreNotRunningAndTheEntriesItDoesNotKnow() throws Exception {
        String text = "INT. STUDIO - DAY\n\n/* Fountainizer\nPlugins: at.a\nLater: kept\n*/\n";
        fx(() -> document.load(FILE, text));

        fx(() -> document.namePluginsUsed(Set.of()));

        assertEquals(Set.of("at.a"), fx(document::options).plugins());
        assertEquals(text, fx(document::text));
        fx(() -> document.namePluginsUsed(Set.of("at.a")));
        assertEquals("INT. STUDIO - DAY\n\n/* Fountainizer\nLater: kept\n*/\n", fx(document::text),
                "a running plugin the text does not use is no longer named");
    }

    @Test
    void renamingAMarkedCharacterRenamesItInTheOptions() throws Exception {
        String text = "INT. STUDIO - DAY\n\nJIM\nHi.\n\n/* Fountainizer\nOptions: highlight Jim\n*/\n";
        fx(() -> document.load(FILE, text));
        await(() -> document.parsedScript().text().equals(document.editorText())
                && !document.parsed().metaData().getCharacters().isEmpty());

        fx(() -> document.renameCharacters(List.of("JIM"), "JAMES"));

        assertEquals(java.util.Set.of("JAMES"), fx(document::options).marks().keySet());
        assertEquals("INT. STUDIO - DAY\n\nJAMES\nHi.\n\n/* Fountainizer\nOptions: mark JAMES #fff59d\n*/\n",
                fx(document::text));
    }

    @Test
    void aNameTypedOnTheWayThatIsAnothersLeavesTheOtherAsItIs() throws Exception {
        String text = "INT. STUDIO - DAY\n\nJIM\nHi.\n\nBOB\nHo.\n\nJIM + ANNA\nNa.\n";
        fx(() -> document.load(FILE, text));
        await(() -> document.parsedScript().text().equals(document.editorText())
                && !document.parsed().metaData().getCharacters().isEmpty());

        ScriptDocument.LiveRename live = fx(() -> document.renameLive("JIM", () -> { })).orElseThrow();
        fx(() -> {
            live.show("BOB");
            return null;
        });
        assertEquals("INT. STUDIO - DAY\n\nBOB\nHi.\n\nBOB\nHo.\n\nBOB + ANNA\nNa.\n", fx(document::editorText));
        fx(() -> {
            live.show("BOBBY");
            return null;
        });
        assertEquals("INT. STUDIO - DAY\n\nBOBBY\nHi.\n\nBOB\nHo.\n\nBOBBY + ANNA\nNa.\n", fx(document::editorText),
                "the lines of JIM, not those of BOB");

        fx(() -> {
            live.takeBack();
            return null;
        });
        assertEquals(text, fx(document::editorText));
        assertFalse(fx(() -> document.tabTitle().getText()).startsWith("•"), "given back: no change");
    }

    @Test
    void theNameTakenIsOneStepToUndo() throws Exception {
        String text = "INT. STUDIO - DAY\n\nJIM\nHi.\n";
        fx(() -> document.load(FILE, text));
        await(() -> document.parsedScript().text().equals(document.editorText())
                && !document.parsed().metaData().getCharacters().isEmpty());

        ScriptDocument.LiveRename live = fx(() -> document.renameLive("JIM", () -> { })).orElseThrow();
        fx(() -> {
            live.show("J");
            live.show("Ja");
            live.show("Jam");
            live.takeBack();
            document.renameCharacters(List.of("JIM"), "Jam");
            return null;
        });
        assertEquals("INT. STUDIO - DAY\n\n@Jam\nHi.\n", fx(document::editorText));

        fx(() -> {
            document.editor().undo();
            return null;
        });
        assertEquals(text, fx(document::editorText), "one undo gives back the name as it was");
    }

    @Test
    void thoseThatFollowThemAreToldOfNewDetailsAndOptions() throws Exception {
        fx(() -> document.load(FILE, "INT. STUDIO - DAY\n\nJIM\nHi.\n"));
        List<Object> told = new java.util.ArrayList<>();
        fx(() -> {
            document.characterDetailsProperty().addListener((observable, before, details) -> told.add(details));
            document.optionsProperty().addListener((observable, before, options) -> told.add(options));
        });

        at.felixb.fountainizer.ui.editorui.parser.dialect.CharacterNotes jim =
                at.felixb.fountainizer.ui.editorui.parser.dialect.CharacterNotes.empty("JIM").withGender("male");
        fx(() -> document.noteCharacterDetails(jim));
        ScriptOptions options = ScriptOptions.of(Map.of("Options", "no title page"));
        fx(() -> document.apply(document.properties().withOptions(options), false));

        assertEquals(List.of(List.of(jim), options), told);
        assertEquals(List.of(jim), fx(() -> document.characterDetailsProperty().get()));
        assertEquals(options, fx(() -> document.optionsProperty().get()));
    }

    private static void await(Callable<Boolean> condition) throws Exception {
        long end = System.currentTimeMillis() + 10_000;
        while (!fx(condition)) {
            assertTrue(System.currentTimeMillis() < end, "parsed");
            Thread.sleep(20);
        }
    }

    private static <T> T fx(Callable<T> action) throws Exception {
        CompletableFuture<T> done = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                done.complete(action.call());
            } catch (Throwable e) {
                done.completeExceptionally(e);
            }
        });
        return done.get(10, TimeUnit.SECONDS);
    }

    private static void fx(Runnable action) throws Exception {
        fx(() -> {
            action.run();
            return null;
        });
    }
}
