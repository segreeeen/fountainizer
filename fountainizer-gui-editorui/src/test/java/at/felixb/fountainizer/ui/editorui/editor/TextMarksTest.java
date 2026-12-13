package at.felixb.fountainizer.ui.editorui.editor;

import at.felixb.fountainizer.ui.editorui.theme.Palettes;
import at.felixb.fountainizer.ui.editorui.theme.Theme;
import javafx.application.Platform;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Marks in the text: drawn over the highlighting, moved with the text, replaced and taken away together. */
class TextMarksTest {

    private static final TextMarkStyle WAVY = new TextMarkStyle(TextMarkStyle.Kind.WAVY, "-fe-transition");
    private static final TextMarkStyle BACKGROUND = new TextMarkStyle(TextMarkStyle.Kind.BACKGROUND, "#3a7bd5");

    @BeforeAll
    static void startJavaFx() {
        try {
            Platform.startup(() -> { });
        } catch (IllegalStateException e) {
            // started by another test
        }
        Platform.runLater(() -> Theme.use(Palettes.builtIn().getFirst()));
    }

    private static void withEditor(Consumer<ScriptEditor> test) throws Exception {
        CompletableFuture<Void> done = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                ScriptEditor editor = new ScriptEditor();
                test.accept(editor);
                editor.close();
                done.complete(null);
            } catch (Throwable e) {
                done.completeExceptionally(e);
            }
        });
        done.get(10, TimeUnit.SECONDS);
    }

    /** The text with its whole length highlighted as action. */
    private static void show(ScriptEditor editor, String text) {
        editor.setText(text);
        editor.showHighlighting(List.of(new StyledSpan(text.length(), List.of("action"))));
    }

    private static Collection<String> stylesAt(ScriptEditor editor, int position) {
        return editor.area().getStyleOfChar(position);
    }

    @Test
    void marksAreDrawnOverTheHighlighting() throws Exception {
        withEditor(editor -> {
            show(editor, "Anna geht nach Hause.");
            TextMarks marks = editor.addMarks();
            marks.show(editor.version(), List.of(new TextMark(5, 9, WAVY, Optional.empty()),
                    new TextMark(7, 14, BACKGROUND, Optional.of("hier"))));
            assertEquals(List.of("action"), List.copyOf(stylesAt(editor, 4)));
            assertEquals(List.of("action", WAVY.styleClass()), List.copyOf(stylesAt(editor, 5)));
            assertEquals(List.of("action", WAVY.styleClass(), BACKGROUND.styleClass()),
                    List.copyOf(stylesAt(editor, 8)));
            assertEquals(List.of("action", BACKGROUND.styleClass()), List.copyOf(stylesAt(editor, 13)));
            assertTrue(editor.area().getStylesheets().stream().anyMatch(sheet -> sheet.startsWith("data:")));

            marks.close();
            assertEquals(List.of("action"), List.copyOf(stylesAt(editor, 8)));
        });
    }

    @Test
    void aPlaceFoundHidesTheBackgroundOfAMark() throws Exception {
        withEditor(editor -> {
            show(editor, "Anna geht nach Hause.");
            editor.addMarks().show(editor.version(), List.of(new TextMark(0, 9, BACKGROUND, Optional.empty())));
            editor.showMatches(List.of(new at.felixb.fountainizer.ui.editorui.text.TextSearch.Match(5, 9)), -1);
            assertTrue(stylesAt(editor, 2).contains(BACKGROUND.styleClass()));
            assertFalse(stylesAt(editor, 6).contains(BACKGROUND.styleClass()));
            assertTrue(stylesAt(editor, 6).contains("find-match"));
        });
    }

    @Test
    void textInsertedAtTheEdgesOfAMarkStaysOutside() throws Exception {
        withEditor(editor -> {
            show(editor, "Anna geht nach Hause.");
            TextMarks marks = editor.addMarks();
            marks.show(editor.version(), List.of(new TextMark(5, 9, WAVY, Optional.empty())));
            TextMarks.Placed mark = marks.placed().getFirst();
            editor.replace(5, 5, "nun ", false);
            assertEquals(9, mark.from().position());
            editor.replace(13, 13, " gerne", false);
            assertEquals(13, mark.to().position());
            editor.replace(0, 0, "Und ", false);
            assertEquals(List.of(13, 17), List.of(mark.from().position(), mark.to().position()));
            editor.replace(13, 17, "", false); // all of its text removed
            assertFalse(mark.isShown());
        });
    }

    @Test
    void marksOfAnOlderVersionAreMovedThroughWhatCameSince() throws Exception {
        withEditor(editor -> {
            show(editor, "Anna geht.");
            long parsed = editor.version();
            editor.replace(0, 0, "Und ", false);
            TextMarks marks = editor.addMarks();
            marks.show(parsed, List.of(new TextMark(5, 9, WAVY, Optional.empty())));
            assertEquals(List.of(9, 13), List.of(marks.placed().getFirst().from().position(),
                    marks.placed().getFirst().to().position()));
        });
    }

    @Test
    void newMarksReplaceTheOldOnesAndWrongOnesChangeNothing() throws Exception {
        withEditor(editor -> {
            show(editor, "Anna geht.");
            TextMarks marks = editor.addMarks();
            marks.show(editor.version(), List.of(new TextMark(0, 4, WAVY, Optional.empty())));
            TextMarks.Placed first = marks.placed().getFirst();
            marks.show(editor.version(), List.of(new TextMark(5, 9, WAVY, Optional.empty())));
            assertTrue(first.from().isReleased());
            assertEquals(5, marks.placed().getFirst().from().position());

            assertThrows(IllegalArgumentException.class, () -> marks.show(editor.version(),
                    List.of(new TextMark(0, 2, WAVY, Optional.empty()), new TextMark(5, 99, WAVY, Optional.empty()))));
            assertEquals(1, marks.placed().size());
            assertEquals(5, marks.placed().getFirst().from().position());
        });
    }
}
