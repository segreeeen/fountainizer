package at.felixb.fountainizer.ui.editorui.editor;

import at.felixb.fountainizer.ui.editorui.theme.PaletteRole;
import at.felixb.fountainizer.ui.editorui.theme.Palettes;
import at.felixb.fountainizer.ui.editorui.theme.Theme;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.paint.Paint;
import javafx.stage.Stage;
import org.fxmisc.richtext.SelectionPath;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The background of the cursor's line, measured in a shown editor. */
class CurrentLineTest {

    private static final double WINDOW_HEIGHT = 500;

    @BeforeAll
    static void startJavaFx() {
        try {
            Platform.startup(() -> { });
        } catch (IllegalStateException e) {
            // started by another test
        }
        Platform.setImplicitExit(false);
        Platform.runLater(() -> Theme.use(Palettes.builtIn().getFirst()));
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

    /** Lets the editor lay itself out for a few frames. */
    private static void settle() throws Exception {
        for (int i = 0; i < 10; i++) {
            fx(() -> null);
            Thread.sleep(30);
        }
    }

    /** The drawn backgrounds of the cursor's line: paths of selections in the color of the current line. */
    private static List<SelectionPath> backgrounds(Node node, Paint fill) {
        List<SelectionPath> found = new ArrayList<>();
        if (node instanceof SelectionPath path && fill.equals(path.getHighlightFill()) && !path.getElements().isEmpty()) {
            found.add(path);
        } else if (node instanceof Parent parent) {
            parent.getChildrenUnmodifiable().forEach(child -> found.addAll(backgrounds(child, fill)));
        }
        return found;
    }

    private static double heightOfBackground(ScriptEditor editor) {
        List<SelectionPath> drawn = backgrounds(editor.node(), Theme.palette().color(PaletteRole.CURRENT_LINE));
        assertEquals(1, drawn.size(), "one line has the background");
        return drawn.getFirst().getBoundsInLocal().getHeight();
    }

    @Test
    void onTheLastLineOnlyThatLineHasTheBackground() throws Exception {
        ScriptEditor editor = fx(ScriptEditor::new);
        Stage stage = fx(() -> {
            Stage shown = new Stage();
            shown.setScene(new Scene((Parent) editor.node(), 600, WINDOW_HEIGHT));
            shown.show();
            editor.setText("INT. KÜCHE – NACHT\n\nAnna wartet.\n\nBert kommt.");
            return shown;
        });
        try {
            settle();
            fx(() -> {
                editor.goTo(0, 0);
                return null;
            });
            settle();
            double firstLine = fx(() -> heightOfBackground(editor));

            fx(() -> {
                editor.goTo(4, 3);
                return null;
            });
            settle();
            double lastLine = fx(() -> heightOfBackground(editor));
            assertTrue(lastLine < WINDOW_HEIGHT / 4, "not the space below the text: " + lastLine);
            assertTrue(lastLine <= firstLine * 2, "about one line: " + lastLine + " against " + firstLine);

            fx(() -> {
                editor.setText("INT. KÜCHE – NACHT\n\nAnna wartet.\n\n");
                editor.goTo(4, 0);
                return null;
            });
            settle();
            double emptyLastLine = fx(() -> heightOfBackground(editor));
            assertTrue(emptyLastLine < WINDOW_HEIGHT / 4, "also an empty last line: " + emptyLastLine);
        } finally {
            fx(() -> {
                stage.close();
                return null;
            });
        }
    }
}
