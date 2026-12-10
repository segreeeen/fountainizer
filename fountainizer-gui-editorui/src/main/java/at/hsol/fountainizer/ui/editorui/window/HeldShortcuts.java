package at.hsol.fountainizer.ui.editorui.window;

import javafx.scene.Scene;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.stage.Window;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * The shortcuts of the actions that are held in one window (plugin spec, 7.1): pressing the keys presses the action,
 * releasing the main key releases it. The keys are caught before the window's other shortcuts and before the
 * editor, so that they neither run the action once more as an accelerator nor type anything. Holding the keys does
 * not press it again. When the window loses the focus, every action still pressed is released.
 */
final class HeldShortcuts {

    /** An action that is pressed, with the target it was pressed for. */
    private record Pressed(WindowAction action, ActionTarget target) {
    }

    private final Supplier<ActionTarget> target;
    private Map<KeyCombination, WindowAction> shortcuts = Map.of();
    /** By main key: what is pressed now. */
    private final Map<KeyCode, Pressed> pressed = new HashMap<>();

    /** @param target what an action is pressed for: asked each time, for the script in front */
    HeldShortcuts(Scene scene, Window window, Supplier<ActionTarget> target) {
        this.target = target;
        scene.addEventFilter(KeyEvent.KEY_PRESSED, this::pressed);
        scene.addEventFilter(KeyEvent.KEY_RELEASED, this::released);
        window.focusedProperty().addListener((observable, was, focused) -> {
            if (!focused) {
                releaseAll();
            }
        });
    }

    /** The shortcuts from now on, by keys. */
    void use(Map<KeyCombination, WindowAction> shortcuts) {
        this.shortcuts = Map.copyOf(shortcuts);
    }

    private void pressed(KeyEvent event) {
        if (pressed.containsKey(event.getCode())) {
            event.consume(); // held down: the key repeats, the action does not
            return;
        }
        shortcuts.entrySet().stream().filter(entry -> entry.getKey().match(event)).findFirst().ifPresent(entry -> {
            event.consume();
            ActionTarget at = target.get();
            if (entry.getValue().press(at)) {
                pressed.put(event.getCode(), new Pressed(entry.getValue(), at));
            }
        });
    }

    private void released(KeyEvent event) {
        Pressed was = pressed.remove(event.getCode());
        if (was != null) {
            event.consume();
            was.action().release(was.target());
        }
    }

    private void releaseAll() {
        List<Pressed> all = List.copyOf(pressed.values());
        pressed.clear();
        all.forEach(was -> was.action().release(was.target()));
    }
}
