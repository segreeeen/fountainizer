package at.felixb.fountainizer.ui.editorui.plugin;

import at.felixb.fountainizer.plugin.action.Key;
import javafx.scene.input.KeyCode;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/** Every key of the plugin API has a key of JavaFX. */
class PluginCommandKeysTest {

    @Test
    void everyKeyHasAKeyOfJavaFx() {
        for (Key key : Key.values()) {
            assertNotNull(PluginCommand.code(key), key.name());
        }
        assertEquals(KeyCode.DIGIT7, PluginCommand.code(Key.DIGIT_7));
        assertEquals(KeyCode.BACK_SPACE, PluginCommand.code(Key.BACKSPACE));
    }
}
