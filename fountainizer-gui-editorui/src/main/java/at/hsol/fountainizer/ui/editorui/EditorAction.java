package at.hsol.fountainizer.ui.editorui;

import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;

import java.util.Locale;
import java.util.Map;

/**
 * Everything the user can do with a shortcut (spec, 4.13): the File menu, the toolbar over the editor (spec, 4.12),
 * completing a name, the keys on lines, and the View menu (4.45). Each action has a default shortcut, or none; the current ones are in {@link Shortcuts}.
 */
enum EditorAction {

    NEW(Group.FILE, "Shortcut+N"),
    OPEN(Group.FILE, "Shortcut+O"),
    SAVE(Group.FILE, "Shortcut+S"),
    SAVE_AS(Group.FILE, "Shortcut+Shift+S"),
    EXPORT(Group.FILE, "Shortcut+E"),
    PROPERTIES(Group.FILE, null),
    VERSIONS(Group.FILE, null),
    UNSAVED(Group.FILE, null),
    CLOSE_TAB(Group.FILE, "Shortcut+W"),
    SETTINGS(Group.FILE, "Shortcut+Comma"),
    QUIT(Group.FILE, "Shortcut+Q"),

    BOLD(Group.EMPHASIS, "Shortcut+B"),
    ITALIC(Group.EMPHASIS, "Shortcut+I"),
    UNDERLINE(Group.EMPHASIS, "Shortcut+U"),
    NOTE(Group.EMPHASIS, null),
    BONEYARD(Group.EMPHASIS, null),

    HEADING(Group.ELEMENTS, null),
    CHARACTER(Group.ELEMENTS, null),
    TRANSITION(Group.ELEMENTS, null),
    CENTERED(Group.ELEMENTS, null),
    LYRICS(Group.ELEMENTS, null),
    PAGE_BREAK(Group.ELEMENTS, null),

    /** Ctrl, not the platform's shortcut key: Cmd+Space opens the search on a Mac. */
    COMPLETE_NAME(Group.EDITOR, "Ctrl+Space"),
    /** The zoom of all editors (spec, 4.21); with the keypad's keys, too ({@link #KEYPAD_ZOOM}). */
    ZOOM_IN(Group.EDITOR, "Shortcut+Plus"),
    ZOOM_OUT(Group.EDITOR, "Shortcut+Minus"),
    ZOOM_RESET(Group.EDITOR, "Shortcut+0"),
    /** The search bar (spec, 4.32). */
    FIND(Group.EDITOR, "Shortcut+F"),
    /** Search and replace (spec, 4.30). */
    FIND_REPLACE(Group.EDITOR, "Shortcut+H"),
    /** Enter: a new element, an empty line above it (spec, 4.38, 4.45). */
    NEW_ELEMENT(Group.EDITOR, "Enter"),
    /** Shift+Enter: exactly one line break (spec, 4.38, 4.45). */
    NEW_LINE(Group.EDITOR, "Shift+Enter"),
    /** The line, or the take in a character line, one up or down (spec, 4.39). */
    MOVE_UP(Group.EDITOR, "Shortcut+Shift+Up"),
    MOVE_DOWN(Group.EDITOR, "Shortcut+Shift+Down"),
    /** The editor one line up or down, the cursor where it is (spec, 4.40). */
    SCROLL_UP(Group.EDITOR, "Shortcut+Up"),
    SCROLL_DOWN(Group.EDITOR, "Shortcut+Down"),
    /** The scene or character at the cursor in the script details, as Strg+Klick (spec, 4.37). */
    SHOW_IN_DETAILS(Group.EDITOR, "Shortcut+Enter"),

    /** The entries of the View menu (spec, 4.45): show or hide a pane, and the layout as at first. */
    TOOLBAR(Group.VIEW, null),
    SEARCH(Group.VIEW, null),
    PREVIEW(Group.VIEW, null),
    DETAILS(Group.VIEW, null),
    RESET_LAYOUT(Group.VIEW, null);

    /** Actions on the text of the editor, run by the editor itself ({@code ScriptEditor}). */
    static final java.util.Set<EditorAction> IN_EDITOR = java.util.EnumSet.of(NEW_ELEMENT, NEW_LINE, MOVE_UP,
            MOVE_DOWN, SCROLL_UP, SCROLL_DOWN, SHOW_IN_DETAILS);

    /** Plus, minus and 0 of the keypad zoom with the shortcut key, whatever the shortcuts are. */
    static final Map<KeyCombination, EditorAction> KEYPAD_ZOOM = Map.of(
            KeyCombination.valueOf("Shortcut+Add"), ZOOM_IN,
            KeyCombination.valueOf("Shortcut+Subtract"), ZOOM_OUT,
            new KeyCodeCombination(KeyCode.NUMPAD0, KeyCombination.SHORTCUT_DOWN), ZOOM_RESET);

    /** Where the action is listed in the settings. */
    enum Group {
        FILE, EMPHASIS, ELEMENTS, EDITOR, VIEW;

        String messageKey() {
            return "shortcuts.group." + name().toLowerCase(Locale.ROOT);
        }
    }

    private final Group group;
    private final String defaultShortcut;

    EditorAction(Group group, String defaultShortcut) {
        this.group = group;
        this.defaultShortcut = defaultShortcut;
    }

    Group group() {
        return group;
    }

    /** The shortcut it has unless the user changes it; null if it has none. */
    KeyCombination defaultShortcut() {
        return defaultShortcut == null ? null : KeyCombination.valueOf(defaultShortcut);
    }

    /** Whether Enter alone, and Shift+Enter, may be its shortcut: it is typing a line break (spec, 4.45). */
    boolean takesPlainEnter() {
        return this == NEW_ELEMENT || this == NEW_LINE;
    }

    /** Whether the action is a button of the toolbar over the editor, run on the script of the selected tab. */
    boolean onScript() {
        return group == Group.EMPHASIS || group == Group.ELEMENTS;
    }

    /**
     * The name of the action: its menu entry for the File and the View menu ({@code SAVE_AS} is
     * {@code menu.file.saveAs}), else {@code action.<name>} ({@code PAGE_BREAK} is {@code action.pageBreak}, with
     * ".tip" the tooltip).
     */
    String messageKey() {
        String prefix = switch (group) {
            case FILE -> "menu.file.";
            case VIEW -> "menu.view.";
            default -> "action.";
        };
        return prefix + camelCase();
    }

    /** {@code SAVE_AS} is {@code saveAs}; also the key in the settings file. */
    String camelCase() {
        String[] words = name().toLowerCase(Locale.ROOT).split("_");
        StringBuilder key = new StringBuilder(words[0]);
        for (int i = 1; i < words.length; i++) {
            key.append(Character.toUpperCase(words[i].charAt(0))).append(words[i].substring(1));
        }
        return key.toString();
    }
}
