package at.felixb.fountainizer.ui.editorui.editor;

import at.felixb.fountainizer.ui.editorui.text.CharacterRenaming.Edit;
import at.felixb.fountainizer.ui.editorui.theme.Palettes;
import at.felixb.fountainizer.ui.editorui.theme.Theme;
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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Changes tried out are in the text, but no step to undo, and they are taken back as a whole. */
class ScriptEditorTrialTest {

    @BeforeAll
    static void startJavaFx() {
        try {
            Platform.startup(() -> { });
        } catch (IllegalStateException e) {
            // started by another test
        }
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
    void takenBackTheHistoryIsAsItWas() throws Exception {
        withEditor(editor -> {
            editor.setText("ANNA\nHi.\n");
            editor.replace(0, 0, "X", false); // a step of the user
            List<ChangeSet> told = new ArrayList<>();
            editor.onChange(told::add);

            ScriptEditor.Trial trial = editor.tryOut(() -> { }).orElseThrow();
            trial.change(List.of(new Edit(1, 5, "BOB")));
            trial.change(List.of(new Edit(1, 4, "BOBO")));
            assertEquals("XBOBO\nHi.\n", editor.getText());
            trial.takeBack();

            assertEquals("XANNA\nHi.\n", editor.getText());
            assertTrue(told.stream().allMatch(step -> step.origin() == ChangeOrigin.TRIAL));
            assertFalse(trial.isRunning());
            editor.undo(); // the user's step, not one of the trial
            assertEquals("ANNA\nHi.\n", editor.getText());
        });
    }

    @Test
    void whatCouldBeRedoneStays() throws Exception {
        withEditor(editor -> {
            editor.setText("ANNA\nHi.\n");
            editor.replace(0, 0, "X", false);
            editor.undo();

            ScriptEditor.Trial trial = editor.tryOut(() -> { }).orElseThrow();
            trial.change(List.of(new Edit(0, 4, "BOB")));
            trial.takeBack();
            editor.redo();

            assertEquals("XANNA\nHi.\n", editor.getText());
        });
    }

    @Test
    void undoTakesTheTrialBackFirst() throws Exception {
        withEditor(editor -> {
            editor.setText("ANNA\nHi.\n");
            editor.replace(0, 0, "X", false);

            ScriptEditor.Trial trial = editor.tryOut(() -> { }).orElseThrow();
            trial.change(List.of(new Edit(1, 5, "BOB")));
            editor.undo();

            assertEquals("ANNA\nHi.\n", editor.getText());
            assertFalse(trial.isRunning());
        });
    }

    @Test
    void changesFromElsewhereInterruptIt() throws Exception {
        withEditor(editor -> {
            editor.setText("ANNA\nHi.\n");
            editor.replace(0, 0, "X", false);

            ScriptEditor.Trial trial = editor.tryOut(() -> { }).orElseThrow();
            trial.change(List.of(new Edit(1, 5, "BOB")));
            editor.applyRemote(editor.version(), List.of(new Splice(9, 0, "Ho.\n")), Optional.empty());
            assertFalse(trial.isRunning());
            trial.change(List.of(new Edit(1, 4, "MAX"))); // no longer taken
            assertEquals("XBOB\nHi.\nHo.\n", editor.getText());

            trial.takeBack(); // through the change from elsewhere
            assertEquals("XANNA\nHi.\nHo.\n", editor.getText());
            editor.undo(); // the user's step still fits
            assertEquals("ANNA\nHi.\nHo.\n", editor.getText());
        });
    }

    @Test
    void aNewTrialTakesBackTheOneBefore() throws Exception {
        withEditor(editor -> {
            editor.setText("ANNA\nHi.\n");
            ScriptEditor.Trial first = editor.tryOut(() -> { }).orElseThrow();
            first.change(List.of(new Edit(0, 4, "BOB")));

            editor.tryOut(() -> { }).orElseThrow();

            assertEquals("ANNA\nHi.\n", editor.getText());
            assertFalse(first.isRunning());
        });
    }

    @Test
    void nothingIsTriedOutInAScriptThatCanOnlyBeRead() throws Exception {
        withEditor(editor -> {
            editor.setText("ANNA\nHi.\n");
            editor.setEditable(false);
            assertTrue(editor.tryOut(() -> { }).isEmpty());
        });
    }
}
