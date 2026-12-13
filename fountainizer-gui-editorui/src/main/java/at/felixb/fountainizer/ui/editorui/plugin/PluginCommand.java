package at.felixb.fountainizer.ui.editorui.plugin;

import at.felixb.fountainizer.plugin.action.Key;
import at.felixb.fountainizer.plugin.action.Modifier;
import at.felixb.fountainizer.plugin.action.Shortcut;
import at.felixb.fountainizer.ui.editorui.settings.Command;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * An action of a plugin as a {@link Command} of the editor: its shortcut is kept and set like
 * those of the editor's own actions, in a section of its plugin.
 *
 * @param id {@code plugin.<plugin-id>.<action-id>}
 */
record PluginCommand(String id, String label, Section section, Optional<KeyCombination> defaultShortcut)
        implements Command {

    /** The keys of {@code shortcut}, as the editor writes them. */
    static KeyCombination keys(Shortcut shortcut) {
        List<KeyCombination.Modifier> modifiers = new ArrayList<>();
        for (Modifier modifier : shortcut.modifiers()) {
            modifiers.add(switch (modifier) {
                case SHORTCUT -> KeyCombination.SHORTCUT_DOWN;
                case ALT -> KeyCombination.ALT_DOWN;
                case SHIFT -> KeyCombination.SHIFT_DOWN;
            });
        }
        return new KeyCodeCombination(code(shortcut.key()), modifiers.toArray(KeyCombination.Modifier[]::new));
    }

    static KeyCode code(Key key) {
        return switch (key) {
            case DIGIT_0, DIGIT_1, DIGIT_2, DIGIT_3, DIGIT_4, DIGIT_5, DIGIT_6, DIGIT_7, DIGIT_8, DIGIT_9 ->
                    KeyCode.valueOf("DIGIT" + key.name().substring("DIGIT_".length())); // JavaFX: DIGIT0
            case ENTER -> KeyCode.ENTER;
            case ESCAPE -> KeyCode.ESCAPE;
            case SPACE -> KeyCode.SPACE;
            case TAB -> KeyCode.TAB;
            case BACKSPACE -> KeyCode.BACK_SPACE;
            case DELETE -> KeyCode.DELETE;
            case INSERT -> KeyCode.INSERT;
            case PAGE_UP -> KeyCode.PAGE_UP;
            case PAGE_DOWN -> KeyCode.PAGE_DOWN;
            case PLUS -> KeyCode.PLUS;
            case MINUS -> KeyCode.MINUS;
            case COMMA -> KeyCode.COMMA;
            case PERIOD -> KeyCode.PERIOD;
            default -> KeyCode.valueOf(key.name()); // letters, F1 to F12, arrows, Home, End: the same names
        };
    }
}
