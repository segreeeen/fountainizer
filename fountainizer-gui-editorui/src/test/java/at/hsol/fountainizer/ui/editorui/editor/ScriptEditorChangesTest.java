package at.hsol.fountainizer.ui.editorui.editor;

import at.hsol.fountainizer.ui.editorui.text.TextSearch;
import at.hsol.fountainizer.ui.editorui.theme.Palettes;
import at.hsol.fountainizer.ui.editorui.theme.Theme;
import javafx.application.Platform;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Every change of the editor's text is told once, with its origin and version (plugin spec, 8.3). */
class ScriptEditorChangesTest {

    @BeforeAll
    static void startJavaFx() {
        try {
            Platform.startup(() -> { });
        } catch (IllegalStateException e) {
            // started by another test
        }
        // the editor draws the line of the cursor in a color of the palette, which the app sets at its start
        Platform.runLater(() -> Theme.use(Palettes.builtIn().getFirst()));
    }

    /** Runs {@code test} with a new editor on the JavaFX thread. */
    private static void withEditor(Consumer<ScriptEditor> test) throws Exception {
        CompletableFuture<Void> done = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                test.accept(new ScriptEditor());
                done.complete(null);
            } catch (Throwable e) {
                done.completeExceptionally(e);
            }
        });
        done.get(10, TimeUnit.SECONDS);
    }

    @Test
    void eachStepIsToldOnceWithTheNextVersion() throws Exception {
        withEditor(editor -> {
            List<ChangeSet> told = new ArrayList<>();
            editor.onChange(told::add);
            editor.setText("Anna\nBert\n");
            editor.replace(0, 4, "ANNA", false);
            editor.replaceAll(List.of(new TextSearch.Match(0, 1), new TextSearch.Match(5, 6)), "x");

            assertEquals(3, told.size());
            assertEquals(List.of(1L, 2L, 3L), told.stream().map(ChangeSet::version).toList());
            assertEquals(ChangeOrigin.LOAD, told.get(0).origin());
            assertEquals(ChangeOrigin.TYPED, told.get(1).origin());
            assertEquals(List.of(new TextChange(0, "Anna", "ANNA")), told.get(1).changes());
            assertEquals(2, told.get(2).changes().size()); // one step, two places
            assertEquals("xNNA\nxert\n", editor.getText());
            assertEquals(3, editor.version());
            assertEquals(new TextSnapshot("xNNA\nxert\n", 3, editor.snapshot().cursor(),
                    editor.selectionStart(), editor.selectionEnd()), editor.snapshot());
        });
    }

    @Test
    void undoAndRedoAreMarked() throws Exception {
        withEditor(editor -> {
            editor.setText("abc");
            editor.replace(1, 2, "X", false);
            List<ChangeSet> told = new ArrayList<>();
            editor.onChange(told::add);
            editor.undo();
            editor.redo();
            assertEquals(List.of(ChangeOrigin.UNDO, ChangeOrigin.REDO), told.stream().map(ChangeSet::origin).toList());
            assertEquals(List.of(new TextChange(1, "X", "b")), told.get(0).changes());
            assertEquals("aXc", editor.getText());
        });
    }

    @Test
    void anOriginHoldsOnlyForItsChanges() throws Exception {
        withEditor(editor -> {
            List<ChangeSet> told = new ArrayList<>();
            editor.onChange(told::add);
            editor.changing(ChangeOrigin.PLUGIN, Optional.of("dummy"), () -> editor.replace(0, 0, "a", false));
            editor.replace(0, 0, "b", false);
            assertEquals(ChangeOrigin.PLUGIN, told.get(0).origin());
            assertEquals(Optional.of("dummy"), told.get(0).pluginId());
            assertEquals(ChangeOrigin.TYPED, told.get(1).origin());
            assertEquals(Optional.empty(), told.get(1).pluginId());
        });
    }

    @Test
    void anchorsMoveWithTheText() throws Exception {
        withEditor(editor -> {
            editor.setText("Anna geht.");
            TextAnchor left = editor.createAnchor(editor.version(), 5, Gravity.LEFT);
            TextAnchor right = editor.createAnchor(editor.version(), 5, Gravity.RIGHT);
            editor.replace(0, 0, "Und ", false); // before them
            assertEquals(9, left.position());
            assertEquals(9, right.position());
            editor.replace(9, 9, "nun ", false); // exactly at them
            assertEquals(9, left.position());
            assertEquals(13, right.position());
            editor.replace(4, 17, "", false); // the text around both removed
            assertEquals(4, left.position());
            assertEquals(4, right.position());
            editor.undo(); // undo moves them too, but not back where they were
            assertEquals(4, left.position());
            assertEquals(17, right.position());
        });
    }

    @Test
    void anAnchorOfAnOlderVersionIsMovedThroughWhatCameSince() throws Exception {
        withEditor(editor -> {
            editor.setText("abc");
            long known = editor.version();
            Object plugin = new Object();
            editor.history().hold(plugin, known);
            editor.replace(0, 0, "xx", false);
            assertEquals(4, editor.createAnchor(known, 2, Gravity.LEFT).position());

            editor.history().release(plugin);
            for (int i = 0; i < ChangeHistory.ALWAYS_KEPT; i++) {
                editor.replace(0, 0, "x", false); // the latest steps are kept even so
            }
            assertThrows(IllegalArgumentException.class, () -> editor.createAnchor(known, 2, Gravity.LEFT));
            assertThrows(IllegalArgumentException.class, // behind the end
                    () -> editor.createAnchor(editor.version(), editor.getText().length() + 1, Gravity.LEFT));
        });
    }

    @Test
    void releasedAnchorsStayWhereTheyWere() throws Exception {
        withEditor(editor -> {
            editor.setText("abc");
            TextAnchor released = editor.createAnchor(editor.version(), 1, Gravity.LEFT);
            TextAnchor kept = editor.createAnchor(editor.version(), 1, Gravity.LEFT);
            released.release();
            editor.replace(0, 0, "x", false);
            assertEquals(1, released.position());
            assertEquals(2, kept.position());

            editor.close();
            assertTrue(kept.isReleased());
            assertThrows(IllegalStateException.class, () -> editor.createAnchor(editor.version(), 0, Gravity.LEFT));
        });
    }

    @Test
    void changesFromElsewhereAreMovedThroughWhatWasTypedSince() throws Exception {
        withEditor(editor -> {
            editor.setText("Anna");
            long known = editor.version();
            editor.history().hold(this, known); // as for a plugin that knows this version
            editor.replace(4, 4, "!", false);
            List<ChangeSet> told = new ArrayList<>();
            editor.onChange(told::add);

            editor.applyRemote(known, List.of(new Splice(0, 0, "Bert und ")), Optional.of("collab"));
            assertEquals("Bert und Anna!", editor.getText());
            assertEquals(ChangeOrigin.REMOTE, told.getFirst().origin());
            assertEquals(Optional.of("collab"), told.getFirst().pluginId());

            editor.undo(); // only the own change
            assertEquals("Bert und Anna", editor.getText());
            assertThrows(IllegalArgumentException.class,
                    () -> editor.applyRemote(known, List.of(new Splice(6, 0, "x")), Optional.empty()));
            editor.history().release(this);
            for (int i = 0; i < ChangeHistory.ALWAYS_KEPT; i++) {
                editor.replace(0, 0, "x", false); // the latest steps are kept even so
            }
            assertThrows(IllegalArgumentException.class,
                    () -> editor.applyRemote(known, List.of(new Splice(0, 0, "x")), Optional.empty()));
        });
    }

    @Test
    void theCursorAndTheSelectionMoveWithChangesFromElsewhere() throws Exception {
        withEditor(editor -> {
            editor.setText("Anna geht.");
            editor.select(5, 9);
            editor.applyRemote(editor.version(), List.of(new Splice(0, 0, "Heute ")), Optional.empty());
            assertEquals("geht", editor.selectedText());

            editor.select(5, 5);
            TextAnchor anchor = editor.createAnchor(editor.version(), 5, Gravity.RIGHT);
            editor.applyRemote(editor.version(), List.of(new Splice(5, 0, "X")), Optional.empty());
            assertEquals(5, editor.selectionStart()); // the cursor stays before what came right at it
            assertEquals(6, anchor.position());

            editor.select(0, 5);
            editor.applyRemote(editor.version(), List.of(new Splice(0, 6, "")), Optional.empty());
            assertEquals(0, editor.selectionStart());
            assertEquals(0, editor.selectionEnd());
        });
    }
}
