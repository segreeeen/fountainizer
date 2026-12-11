package at.hsol.fountainizer.ui.editorui.editor;

import at.hsol.fountainizer.ui.editorui.script.ScriptProcessor;
import at.hsol.fountainizer.ui.editorui.settings.EditorAction;
import at.hsol.fountainizer.ui.editorui.text.CharacterRenaming;
import at.hsol.fountainizer.ui.editorui.text.TextSearch;
import at.hsol.fountainizer.ui.editorui.theme.Palettes;
import at.hsol.fountainizer.ui.editorui.theme.Theme;
import javafx.application.Platform;
import javafx.event.Event;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * How undo and redo behave in the editor (spec, 4.34; plugin spec, 12.2): typing is merged into one step, a pause,
 * typing elsewhere or removing after writing starts a new one, the toolbar and renaming are steps of their own, and so
 * on. Written down before the editor got its own history in place of the one of RichTextFX, which behaves the same
 * but for one thing: with RichTextFX, what was removed right after typing went away together with it on undo.
 * <p>
 * Each call of {@link #fx} runs on the JavaFX thread and waits for it; in between, the JavaFX thread is free, as
 * between two keys.
 */
class UndoBehaviourTest {

    /** Longer than the pause after which typing is no longer merged. */
    private static final long PAUSE_MILLIS = 800;

    private ScriptEditor editor;

    @BeforeAll
    static void startJavaFx() throws Exception {
        try {
            Platform.startup(() -> { });
        } catch (IllegalStateException e) {
            // started by another test
        }
        // the editor draws the line of the cursor in a color of the palette, which the app sets at its start
        fx(() -> Theme.use(Palettes.builtIn().getFirst()));
    }

    @BeforeEach
    void makeEditor() throws Exception {
        editor = fx(() -> {
            ScriptEditor made = new ScriptEditor();
            made.completeCharacterNames(() -> new ScriptProcessor().process(made.getText()).parsed());
            return made;
        });
    }

    private static void fx(Runnable action) throws Exception {
        fx(() -> {
            action.run();
            return null;
        });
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

    /** Types {@code text} key by key, each key in a pulse of its own. */
    private void type(String text) throws Exception {
        for (char c : text.toCharArray()) {
            fx(() -> Event.fireEvent(editor.area(), new KeyEvent(KeyEvent.KEY_TYPED, String.valueOf(c), "",
                    KeyCode.UNDEFINED, false, false, false, false)));
        }
    }

    private void press(KeyCode key) throws Exception {
        fx(() -> Event.fireEvent(editor.area(), new KeyEvent(KeyEvent.KEY_PRESSED, "", "", key, false, false, false,
                false)));
    }

    private void load(String text) throws Exception {
        fx(() -> editor.setText(text));
    }

    private void cursorTo(int position) throws Exception {
        fx(() -> editor.select(position, position));
    }

    private void undo() throws Exception {
        fx(editor::undo);
    }

    private void redo() throws Exception {
        fx(editor::redo);
    }

    private String text() throws Exception {
        return fx(editor::getText);
    }

    private int cursor() throws Exception {
        return fx(() -> editor.area().getCaretPosition());
    }

    private static void pause() throws InterruptedException {
        Thread.sleep(PAUSE_MILLIS);
    }

    // ---- Typing ----

    @Test
    void typingIsOneStep() throws Exception {
        load("");
        type("Anna");
        undo();
        assertEquals("", text());
        assertEquals(0, cursor());
        redo();
        assertEquals("Anna", text());
        assertEquals(4, cursor());
    }

    @Test
    void whatIsRemovedRightAfterTypingComesBackWithUndo() throws Exception {
        load("");
        type("Anna geht");
        for (int i = 0; i < 4; i++) {
            press(KeyCode.BACK_SPACE); // the keys in a row are one step
        }
        assertEquals("Anna ", text());
        undo();
        assertEquals("Anna geht", text());
        undo();
        assertEquals("", text());
    }

    @Test
    void writingAndRemovingTakeTurnsInSteps() throws Exception {
        load("");
        type("Annx");
        press(KeyCode.BACK_SPACE);
        type("a");
        assertEquals("Anna", text());
        undo();
        assertEquals("Ann", text());
        undo();
        assertEquals("Annx", text());
        undo();
        assertEquals("", text());
    }

    @Test
    void aPauseStartsANewStep() throws Exception {
        load("");
        type("Anna");
        pause();
        type(" geht");
        undo();
        assertEquals("Anna", text());
        undo();
        assertEquals("", text());
    }

    @Test
    void typingElsewhereStartsANewStep() throws Exception {
        load("");
        type("ab");
        cursorTo(0);
        type("x");
        assertEquals("xab", text());
        undo();
        assertEquals("ab", text());
        assertEquals(0, cursor());
        undo();
        assertEquals("", text());
    }

    @Test
    void removingASelectionAndUndoingIt() throws Exception {
        load("Anna geht");
        fx(() -> editor.select(4, 9));
        press(KeyCode.BACK_SPACE);
        assertEquals("Anna", text());
        undo();
        assertEquals("Anna geht", text());
        assertEquals(9, cursor()); // behind what came back; the selection does not
    }

    @Test
    void typingAfterUndoDropsWhatCouldBeRedone() throws Exception {
        load("");
        type("Anna");
        undo();
        type("Bert");
        redo();
        assertEquals("Bert", text());
        undo();
        assertEquals("", text());
    }

    @Test
    void typingRightAfterUndoIsANewStep() throws Exception {
        load("");
        type("Anna");
        pause();
        type(" geht");
        undo();
        type(" kommt");
        undo();
        assertEquals("Anna", text());
    }

    // ---- Pasting ----

    @Test
    void pastingRightAfterTypingThereBelongsToItsStep() throws Exception {
        load("");
        type("Anna ");
        fx(() -> editor.area().replaceSelection("geht")); // what pasting does with the text of the clipboard
        undo();
        assertEquals("", text());
    }

    @Test
    void pastingOverASelectionAndUndoingIt() throws Exception {
        load("Anna geht.");
        fx(() -> editor.select(5, 9));
        fx(() -> editor.area().replaceSelection("läuft"));
        assertEquals("Anna läuft.", text());
        undo();
        assertEquals("Anna geht.", text());
        assertEquals(9, cursor());
        redo();
        assertEquals("Anna läuft.", text());
        assertEquals(10, cursor());
    }

    // ---- The toolbar and the editor's own actions ----

    @Test
    void theToolbarIsAStepOfItsOwn() throws Exception {
        load("");
        type("Anna");
        fx(() -> editor.select(0, 4));
        fx(() -> editor.run(EditorAction.BOLD));
        assertEquals("**Anna**", text());
        type("x"); // replaces the selection the toolbar left; its own step again
        undo();
        assertEquals("**Anna**", text());
        undo();
        assertEquals("Anna", text());
        undo();
        assertEquals("", text());
    }

    @Test
    void movingALineIsAStepOfItsOwn() throws Exception {
        load("Eins\nZwei\n");
        cursorTo(0);
        type("x");
        fx(() -> editor.run(EditorAction.MOVE_DOWN));
        String moved = text();
        assertEquals("Zwei\nxEins\n", moved);
        undo();
        assertEquals("xEins\nZwei\n", text());
        undo();
        assertEquals("Eins\nZwei\n", text());
        redo();
        redo();
        assertEquals(moved, text());
    }

    @Test
    void aNewElementBelongsToWhatWasTyped() throws Exception {
        load("");
        type("INT. HAUS - TAG");
        fx(() -> editor.run(EditorAction.NEW_ELEMENT));
        type("Anna");
        String written = text();
        undo();
        assertEquals("", text());
        redo();
        assertEquals(written, text());
    }

    // ---- Renaming characters ----

    @Test
    void renamingIsAStepOfItsOwnWithItsHook() throws Exception {
        load("ANNA\nHallo.\n");
        cursorTo(11);
        type("x");
        List<String> hooked = new ArrayList<>();
        fx(() -> editor.edit(List.of(new CharacterRenaming.Edit(0, 4, "BERT")),
                new UndoHook(() -> hooked.add("undone"), () -> hooked.add("redone"))));
        assertEquals("BERT\nHallo.x\n", text());
        undo();
        fx(() -> { }); // the hook may run a little later
        assertEquals("ANNA\nHallo.x\n", text());
        assertEquals(List.of("undone"), hooked);
        redo();
        fx(() -> { });
        assertEquals("BERT\nHallo.x\n", text());
        assertEquals(List.of("undone", "redone"), hooked);
        undo();
        undo(); // the x, without the hook
        fx(() -> { });
        assertEquals("ANNA\nHallo.\n", text());
        assertEquals(List.of("undone", "redone", "undone"), hooked);
    }

    @Test
    void typingRightAfterRenamingIsNotPartOfIt() throws Exception {
        load("ANNA\nHallo.\n");
        cursorTo(4);
        fx(() -> editor.edit(List.of(new CharacterRenaming.Edit(0, 4, "BERT")),
                new UndoHook(() -> { }, () -> { })));
        type("A");
        undo();
        assertEquals("BERT\nHallo.\n", text());
    }

    // ---- Find and replace ----

    @Test
    void replacingOnePlaceIsAStep() throws Exception {
        load("Anna und Anna");
        fx(() -> editor.replace(0, 4, "Bert", false));
        assertEquals("Bert und Anna", text());
        undo();
        assertEquals("Anna und Anna", text());
        assertEquals(4, cursor());
    }

    @Test
    void replacingAllIsOneStep() throws Exception {
        load("Anna und Anna");
        fx(() -> editor.replaceAll(List.of(new TextSearch.Match(0, 4), new TextSearch.Match(9, 13)), "Bert"));
        assertEquals("Bert und Bert", text());
        undo();
        assertEquals("Anna und Anna", text());
        redo();
        assertEquals("Bert und Bert", text());
    }

    // ---- Whole texts ----

    @Test
    void undoDoesNotGoBackBeforeAFileWasOpened() throws Exception {
        load("");
        type("Anna");
        load("Bert");
        undo();
        assertEquals("Bert", text());
        redo();
        assertEquals("Bert", text());
    }

    @Test
    void theTitlePageANewScriptStartsWithCannotBeUndone() throws Exception {
        String titlePage = "Title: Neu\nDraft date: 11.12.2026\n\n";
        fx(() -> editor.replace(0, 0, titlePage, true));
        assertEquals(titlePage.length(), cursor());
        undo();
        assertEquals(titlePage, text());
        type("Anna");
        undo();
        assertEquals(titlePage, text());
        undo();
        assertEquals(titlePage, text());
    }

    @Test
    void changingTheTitlePageLaterCanBeUndone() throws Exception {
        load("Title: Alt\n\nAnna");
        fx(() -> editor.replace(7, 10, "Neu", false));
        undo();
        assertEquals("Title: Alt\n\nAnna", text());
    }

    @Test
    void restoringAnOlderTextCanBeUndone() throws Exception {
        load("neu");
        pause();
        fx(() -> editor.replaceText("alt"));
        assertEquals("alt", text());
        undo();
        assertEquals("neu", text());
    }
}
