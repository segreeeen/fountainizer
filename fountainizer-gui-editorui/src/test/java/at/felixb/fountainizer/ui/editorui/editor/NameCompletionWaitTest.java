package at.felixb.fountainizer.ui.editorui.editor;

import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.ui.editorui.script.ScriptProcessor;
import at.felixb.fountainizer.ui.editorui.settings.EditorAction;
import at.felixb.fountainizer.ui.editorui.theme.Palettes;
import at.felixb.fountainizer.ui.editorui.theme.Theme;
import javafx.application.Platform;
import javafx.event.Event;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.ListView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.stage.Popup;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The list of names when the parse lags behind the text: it opens at once, empty, and gets its names when the text
 * is parsed.
 */
class NameCompletionWaitTest {

    private static final String SCRIPT = "INT. SAAL - TAG\n\nJIM\nHallo.\n\nANNA\nHi.";

    private ScriptEditor editor;
    private Stage stage;
    /** The parse the editor gets; set by the test, as the parser thread would. */
    private ParserResult parse;
    private String parsedText;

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
            made.completeCharacterNames(() -> parse, () -> made.getText().equals(parsedText));
            return made;
        });
        stage = fx(() -> {
            Stage shown = new Stage();
            shown.setScene(new Scene((Parent) editor.node(), 600, 400));
            shown.show();
            editor.setText(SCRIPT);
            parseNow();
            editor.goTo(6, 3);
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

    /** Parses the text as it is now, on the JavaFX thread. */
    private void parseNow() {
        parsedText = editor.getText();
        parse = new ScriptProcessor().process(parsedText).parsed();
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

    /** The names in the list while it is open; empty while it is closed. */
    private static Optional<List<String>> listShown() throws Exception {
        return fx(() -> Window.getWindows().stream()
                .filter(window -> window instanceof Popup && window.isShowing())
                .flatMap(window -> ((Popup) window).getContent().stream())
                .filter(node -> node instanceof ListView<?>)
                .map(node -> ((ListView<?>) node).getItems().stream().map(String::valueOf).toList())
                .findFirst());
    }

    @Test
    void opensEmptyAndGetsTheNamesWhenTheTextIsParsed() throws Exception {
        press(KeyCode.ENTER);
        assertEquals(Optional.of(List.of()), listShown(), "open at once, still without names");

        fx(() -> {
            parseNow();
            editor.scriptParsed();
        });
        settle();
        assertEquals(Optional.of(List.of("JIM")), listShown(), "ANNA spoke last");
    }

    @Test
    void enterInTheEmptyListGoesToTheEditor() throws Exception {
        press(KeyCode.ENTER);
        press(KeyCode.ENTER);
        assertEquals(SCRIPT + "\n\n\n", fx(editor::getText), "the second Enter makes one more line");
    }

    @Test
    void escClosesTheWaitingList() throws Exception {
        press(KeyCode.ENTER);
        press(KeyCode.ESCAPE);
        fx(() -> {
            parseNow();
            editor.scriptParsed();
        });
        settle();
        assertEquals(Optional.empty(), listShown(), "the parse does not open it again");
    }

    @Test
    void withTheParseAtHandTheNamesAreThereAtOnce() throws Exception {
        fx(() -> editor.setText(SCRIPT + "\n\n"));
        fx(() -> {
            parseNow();
            editor.goTo(8, 0);
        });
        fx(() -> editor.run(EditorAction.COMPLETE_NAME));
        settle();
        assertEquals(Optional.of(List.of("JIM")), listShown());
    }
}
