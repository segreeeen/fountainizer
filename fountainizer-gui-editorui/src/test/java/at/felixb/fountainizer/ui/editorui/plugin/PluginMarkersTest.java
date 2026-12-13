package at.felixb.fountainizer.ui.editorui.plugin;

import at.felixb.fountainizer.plugin.component.Color;
import at.felixb.fountainizer.plugin.parsing.Marker;
import at.felixb.fountainizer.plugin.script.Mark;
import at.felixb.fountainizer.plugin.script.MarkStyle;
import at.felixb.fountainizer.ui.editorui.editor.TextMark;
import at.felixb.fountainizer.ui.editorui.editor.TextMarkStyle;
import at.felixb.fountainizer.ui.editorui.editor.TextMarks;
import at.felixb.fountainizer.ui.editorui.extension.Register;
import at.felixb.fountainizer.ui.editorui.extension.Registration;
import at.felixb.fountainizer.ui.editorui.script.ScriptDocument;
import at.felixb.fountainizer.ui.editorui.theme.Palettes;
import at.felixb.fountainizer.ui.editorui.theme.Theme;
import javafx.application.Platform;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The markers of a plugin run after every parse of an open script, on the plugin's thread. */
class PluginMarkersTest {

    /** Marks every "Anna" with a wavy line. */
    private static final Marker ANNA = (text, parsed) -> {
        List<Mark> marks = new ArrayList<>();
        Matcher matcher = Pattern.compile("Anna").matcher(text);
        while (matcher.find()) {
            marks.add(Mark.of(matcher.start(), matcher.end(), MarkStyle.wavy(Color.TRANSITION), "Anna"));
        }
        return marks;
    };

    private ExecutorService pluginThread;
    private final List<Throwable> failures = new ArrayList<>();
    private PluginMarkers markers;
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
        pluginThread = Executors.newSingleThreadExecutor();
        markers = new PluginMarkers(pluginThread, e -> {
            synchronized (failures) {
                failures.add(e);
            }
        });
        document = fx(() -> new ScriptDocument(new Register<>(() -> { })));
        fx(() -> markers.opened(document));
    }

    @AfterEach
    void close() throws Exception {
        fx(() -> {
            markers.closed(document);
            document.close();
        });
        pluginThread.shutdownNow();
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

    private static void await(String what, Callable<Boolean> condition) throws Exception {
        long end = System.currentTimeMillis() + 10_000;
        while (!fx(condition)) {
            assertTrue(System.currentTimeMillis() < end, what);
            Thread.sleep(20);
        }
    }

    /** Where the marks in the document are now, from and to. */
    private List<List<Integer>> marksShown() {
        List<List<Integer>> shown = new ArrayList<>();
        for (TextMarks.Placed mark : shownMarks()) {
            shown.add(List.of(mark.from().position(), mark.to().position()));
        }
        return shown;
    }

    private List<TextMarks.Placed> shownMarks() {
        return document.editor().markSets().stream().flatMap(set -> set.placed().stream()).toList();
    }

    @Test
    void aMarkerMarksTheTextAfterEveryParse() throws Exception {
        Registration added = markers.add(ANNA);
        fx(() -> document.restored("Anna geht.\n"));
        await("the first marks", () -> marksShown().equals(List.of(List.of(0, 4))));
        fx(() -> document.editor().replace(0, 0, "Bert und Anna: ", false));
        await("the marks after the next parse", () -> marksShown().equals(List.of(List.of(9, 13), List.of(15, 19))));
        assertEquals(Optional.of("Anna"), fx(() -> shownMarks().getFirst().tooltip()));

        added.close();
        await("no marks once it is taken away", () -> marksShown().isEmpty());
    }

    @Test
    void aMarkerThatThrowsIsSwitchedOffAndItsMarksGo() throws Exception {
        fx(() -> document.restored("Anna geht.\n"));
        boolean[] broken = {false};
        markers.add((text, parsed) -> {
            if (broken[0]) {
                throw new IllegalStateException("broken");
            }
            return ANNA.marks(text, parsed);
        });
        await("the first marks", () -> marksShown().size() == 1);
        broken[0] = true;
        fx(() -> document.editor().replace(0, 0, "x", false));
        BooleanSupplier failed = () -> {
            synchronized (failures) {
                return failures.size() == 1;
            }
        };
        await("the marker failed", failed::getAsBoolean);
        await("its marks are gone", () -> marksShown().isEmpty());
        assertEquals("broken", failures.getFirst().getMessage());
    }

    @Test
    void marksBeyondTheEndOfTheTextAreAnError() {
        Mark beyond = Mark.of(3, 12, MarkStyle.background(Color.ACCENT));
        assertThrows(IllegalArgumentException.class, () -> PluginMarkers.checked(List.of(beyond), "Anna geht."));
        assertThrows(IllegalArgumentException.class, () -> PluginMarkers.checked(null, "Anna geht."));
        assertEquals(List.of(new TextMark(3, 10, new TextMarkStyle(TextMarkStyle.Kind.BACKGROUND, "-fe-accent"),
                Optional.empty())), PluginMarkers.checked(List.of(Mark.of(3, 10, MarkStyle.background(Color.ACCENT))),
                "Anna geht."));
        assertEquals(new TextMarkStyle(TextMarkStyle.Kind.UNDERLINE, "#3a7bd5"),
                PluginMarkers.textMarkStyle(MarkStyle.underline(Color.hex("#3a7bd5"))));
    }
}
