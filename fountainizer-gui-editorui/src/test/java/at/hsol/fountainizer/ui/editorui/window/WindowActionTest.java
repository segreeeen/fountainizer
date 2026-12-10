package at.hsol.fountainizer.ui.editorui.window;

import at.hsol.fountainizer.ui.editorui.settings.EditorAction;
import javafx.beans.property.SimpleBooleanProperty;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** An action that is held (plugin spec, 7.1): pressed and released, or both at once from a menu. */
class WindowActionTest {

    private final List<String> done = new ArrayList<>();
    private final WindowAction held = WindowAction.held(EditorAction.FIND, "Speak", target -> done.add("press"),
            target -> done.add("release"));

    @Test
    void aClickInAMenuPressesAndReleases() {
        held.run(null);

        assertTrue(held.isHeld());
        assertEquals(List.of("press", "release"), done);
    }

    @Test
    void whatCannotBeUsedIsNotPressedButWhatWasPressedIsReleased() {
        SimpleBooleanProperty enabled = new SimpleBooleanProperty(false);
        WindowAction sometimes = held.enabledWhen(target -> enabled);

        assertFalse(sometimes.press(null));
        enabled.set(true);
        assertTrue(sometimes.press(null));
        enabled.set(false);
        sometimes.release(null);

        assertEquals(List.of("press", "release"), done);
    }

    @Test
    void anActionThatRunsIsNotHeld() {
        WindowAction running = WindowAction.running(EditorAction.FIND, "Find", target -> done.add("run"));

        assertFalse(running.isHeld());
        assertFalse(running.press(null));
        assertEquals(List.of(), done);
    }
}
