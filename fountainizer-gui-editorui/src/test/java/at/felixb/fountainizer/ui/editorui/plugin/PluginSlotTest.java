package at.felixb.fountainizer.ui.editorui.plugin;

import at.felixb.fountainizer.plugin.Value;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A slot of a plugin: its content, its values, its end, and an error of the plugin that replaces only it. */
class PluginSlotTest {

    @BeforeAll
    static void startJavaFx() {
        try {
            Platform.startup(() -> { });
        } catch (IllegalStateException e) {
            // started by another test
        }
        Platform.setImplicitExit(false);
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

    /** Shows values at once, as the editor does for a known value. */
    private static PluginSlot slot(List<Throwable> errors) {
        return new PluginSlot("gallery", "Galerie", errors::add, "Wellenform",
                (value, show) -> show.accept(value.get()));
    }

    @Test
    void theSlotShowsItsContentAndValuesAndIsMarkedWhileItRuns() throws Exception {
        List<Throwable> errors = new ArrayList<>();
        List<Optional<FxActivity.Activity>> marked = new ArrayList<>();
        List<String> shown = new ArrayList<>();
        List<String> disposed = new ArrayList<>();
        Label label = new Label();
        PluginSlot slot = fx(() -> {
            PluginSlot made = slot(errors);
            made.build(fx -> {
                marked.add(FxActivity.current());
                fx.setContent(label);
                fx.bind(Value.of("hallo"), text -> shown.add(text));
                fx.onDispose(() -> disposed.add("weg"));
            });
            return made;
        });
        assertEquals("Wellenform", marked.getFirst().orElseThrow().place());
        assertEquals(Optional.empty(), FxActivity.current(), "no longer marked afterwards");
        assertSame(label, fx(() -> slot.getChildren().getFirst()));
        assertEquals(List.of("hallo"), shown);
        fx(() -> {
            slot.dispose();
            slot.dispose();
            return null;
        });
        assertEquals(List.of("weg"), disposed, "the disposers run once");
        assertTrue(errors.isEmpty());
    }

    @Test
    void anErrorWhileBuildingReplacesOnlyTheSlot() throws Exception {
        List<Throwable> errors = new ArrayList<>();
        PluginSlot slot = fx(() -> {
            PluginSlot made = slot(errors);
            made.build(fx -> {
                throw new IllegalStateException("kaputt");
            });
            return made;
        });
        assertTrue(fx(slot::hasFailed));
        assertEquals("kaputt", errors.getFirst().getMessage());
        assertTrue(fx(() -> ((Label) slot.getChildren().getFirst()).getText()).contains("Galerie"));
    }

    @Test
    void anErrorInAnEventOfTheSlotReplacesIt() throws Exception {
        List<Throwable> errors = new ArrayList<>();
        Button button = fx(Button::new);
        PluginSlot slot = fx(() -> {
            PluginSlot made = slot(errors);
            made.build(fx -> {
                button.setOnMousePressed(event -> {
                    throw new IllegalArgumentException("beim Klick");
                });
                fx.setContent(button);
            });
            new Scene(made, 200, 100);
            return made;
        });
        fx(() -> {
            button.fireEvent(new MouseEvent(MouseEvent.MOUSE_PRESSED, 5, 5, 5, 5, MouseButton.PRIMARY, 1,
                    false, false, false, false, true, false, false, false, false, false, null));
            return null;
        });
        assertTrue(fx(slot::hasFailed));
        assertEquals("beim Klick", errors.getFirst().getMessage());
        assertFalse(fx(() -> slot.getChildren().contains(button)));
    }

    @Test
    void aValueThatThrowsReplacesTheSlotAndStopsTheOthers() throws Exception {
        List<Throwable> errors = new ArrayList<>();
        List<Consumer<Object>> shows = new ArrayList<>();
        List<String> shown = new ArrayList<>();
        PluginSlot slot = fx(() -> {
            PluginSlot made = new PluginSlot("gallery", "Galerie", errors::add, "", (value, show) -> shows.add(show));
            made.build(fx -> {
                fx.bind(Value.of(1), number -> {
                    throw new ArithmeticException("geteilt durch null");
                });
                fx.bind(Value.of("x"), text -> shown.add(text));
            });
            return made;
        });
        fx(() -> {
            shows.get(0).accept(1);
            shows.get(1).accept("nach dem Fehler");
            return null;
        });
        assertTrue(fx(slot::hasFailed));
        assertEquals(List.of(), shown);
    }

    @Test
    void aSlotIsUsedOnTheJavaFxThread() throws Exception {
        PluginSlot slot = fx(() -> slot(new ArrayList<>()));
        assertThrows(IllegalStateException.class, () -> slot.setContent(new Label()));
    }
}
