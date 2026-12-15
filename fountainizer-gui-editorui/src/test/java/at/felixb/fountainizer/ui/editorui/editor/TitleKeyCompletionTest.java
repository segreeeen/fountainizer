package at.felixb.fountainizer.ui.editorui.editor;

import at.felixb.fountainizer.ui.editorui.script.ScriptProcessor;
import at.felixb.fountainizer.ui.editorui.theme.Palettes;
import at.felixb.fountainizer.ui.editorui.theme.Theme;
import javafx.application.Platform;
import javafx.event.Event;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The keys of the title page in the list of suggestions, with real keys in a shown editor: Enter at the end of a
 * line of the title page opens the list with nothing chosen, Down or typing chooses, Enter writes the key.
 */
class TitleKeyCompletionTest {

    private ScriptEditor editor;
    private Stage stage;

    @BeforeAll
    static void startJavaFx() throws Exception {
        try {
            Platform.startup(() -> { });
        } catch (IllegalStateException e) {
            // started by another test
        }
        // each test closes its window; JavaFX must not end with the last one
        Platform.setImplicitExit(false);
        fx(() -> Theme.use(Palettes.builtIn().getFirst()));
    }

    @BeforeEach
    void showEditor() throws Exception {
        editor = fx(() -> {
            ScriptEditor made = new ScriptEditor();
            made.completeCharacterNames(() -> new ScriptProcessor().process(made.getText()).parsed());
            return made;
        });
        stage = fx(() -> {
            Stage shown = new Stage();
            shown.setScene(new Scene((Parent) editor.node(), 600, 400));
            shown.show();
            editor.setText("Title: Das Urteil\n\nINT. SAAL - TAG\n");
            editor.goTo(0, "Title: Das Urteil".length());
            editor.area().requestFocus();
            return shown;
        });
        settle();
    }

    @AfterEach
    void close() throws Exception {
        fx(() -> {
            stage.close();
            return null;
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

    /** Lets the JavaFX thread run what the keys planned: the list opens a moment after Enter. */
    private static void settle() throws Exception {
        for (int i = 0; i < 10; i++) {
            fx(() -> null);
            Thread.sleep(30);
        }
    }

    private void press(KeyCode key) throws Exception {
        fx(() -> Event.fireEvent(editor.area(), new KeyEvent(KeyEvent.KEY_PRESSED, "", "", key, false, false, false,
                false)));
        settle();
    }

    private void type(String text) throws Exception {
        for (char c : text.toCharArray()) {
            fx(() -> Event.fireEvent(editor.area(), new KeyEvent(KeyEvent.KEY_TYPED, String.valueOf(c), "",
                    KeyCode.UNDEFINED, false, false, false, false)));
        }
        settle();
    }

    private String text() throws Exception {
        return fx(editor::getText);
    }

    @Test
    void downAndEnterTakeTheFirstKeyTheTitlePageDoesNotHave() throws Exception {
        press(KeyCode.ENTER);
        press(KeyCode.DOWN);
        press(KeyCode.ENTER);
        assertEquals("Title: Das Urteil\nCredit: \n\nINT. SAAL - TAG\n", text());
        assertEquals("Title: Das Urteil\nCredit: ".length(), (int) fx(() -> editor.area().getCaretPosition()),
                "the cursor behind the key, for the value");
    }

    @Test
    void typingChoosesTheKey() throws Exception {
        press(KeyCode.ENTER);
        type("dr");
        press(KeyCode.ENTER);
        assertEquals("Title: Das Urteil\nDraft date: \n\nINT. SAAL - TAG\n", text());
    }

    @Test
    void enterWithNothingChosenEndsTheTitlePageAsBefore() throws Exception {
        press(KeyCode.ENTER);
        press(KeyCode.ENTER);
        assertEquals("Title: Das Urteil\n\n\n\nINT. SAAL - TAG\n", text());
    }
}
