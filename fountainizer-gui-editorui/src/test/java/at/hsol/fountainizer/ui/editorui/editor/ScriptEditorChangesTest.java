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
            assertEquals(List.of(new TextChange(0, 4, "ANNA")), told.get(1).changes());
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
            assertEquals(List.of(new TextChange(1, 1, "b")), told.get(0).changes());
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
}
