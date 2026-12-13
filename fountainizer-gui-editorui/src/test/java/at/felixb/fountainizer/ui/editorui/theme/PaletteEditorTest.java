package at.felixb.fountainizer.ui.editorui.theme;

import at.felixb.fountainizer.ui.editorui.common.MessageKey;
import at.felixb.fountainizer.ui.editorui.common.Messages;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What the editor of the palettes gives as changed. */
class PaletteEditorTest {

    @BeforeAll
    static void startJavaFx() {
        try {
            Platform.startup(() -> { });
        } catch (IllegalStateException e) {
            // started by another test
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

    private static Optional<Button> button(Node node, String text) {
        if (node instanceof Button button && text.equals(button.getText())) {
            return Optional.of(button);
        }
        if (node instanceof Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) {
                Optional<Button> found = button(child, text);
                if (found.isPresent()) {
                    return found;
                }
            }
        }
        return Optional.empty();
    }

    @Test
    void afterApplyingOnlyNewChangesAreGiven() throws Exception {
        fx(() -> {
            Palette first = Palettes.builtIn().getFirst();
            PaletteEditor editor = new PaletteEditor(List.of(), first);
            assertTrue(editor.changes().saved().isEmpty());

            button(editor.node(), Messages.get(MessageKey.PALETTE_COPY)).orElseThrow().fire();
            assertEquals(1, editor.changes().saved().size(), "the copy is to be written");
            Palette copy = editor.changes().selected();

            editor.applied();
            assertTrue(editor.changes().saved().isEmpty(), "written at Apply");
            assertTrue(editor.changes().deleted().isEmpty());
            assertEquals(copy, editor.changes().selected(), "the palette chosen stays");
            return null;
        });
    }
}
