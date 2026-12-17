package at.felixb.fountainizer.ui.editorui.settings;

import at.felixb.fountainizer.ui.editorui.common.MessageKey;
import at.felixb.fountainizer.ui.editorui.common.Messages;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;

import java.util.EnumSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Everything the user can do with a shortcut: the File menu, the toolbar over the editor,
 * completing a name, the keys on lines, and the View menu. Each action has a default shortcut, or none; the
 * current ones are in {@link Shortcuts}.
 */
public enum EditorAction implements Command {

    NEW(Group.FILE, "Shortcut+N", MessageKey.MENU_FILE_NEW),
    OPEN(Group.FILE, "Shortcut+O", MessageKey.MENU_FILE_OPEN),
    SAVE(Group.FILE, "Shortcut+S", MessageKey.MENU_FILE_SAVE),
    SAVE_AS(Group.FILE, "Shortcut+Shift+S", MessageKey.MENU_FILE_SAVE_AS),
    EXPORT(Group.FILE, "Shortcut+E", MessageKey.MENU_FILE_EXPORT),
    PROPERTIES(Group.FILE, null, MessageKey.MENU_FILE_PROPERTIES),
    VERSIONS(Group.FILE, null, MessageKey.MENU_FILE_VERSIONS),
    UNSAVED(Group.FILE, null, MessageKey.MENU_FILE_UNSAVED),
    CLOSE_TAB(Group.FILE, "Shortcut+W", MessageKey.MENU_FILE_CLOSE_TAB),
    SETTINGS(Group.FILE, "Shortcut+Comma", MessageKey.MENU_FILE_SETTINGS),
    QUIT(Group.FILE, "Shortcut+Q", MessageKey.MENU_FILE_QUIT),

    BOLD(Group.EMPHASIS, "Shortcut+B", MessageKey.ACTION_BOLD, MessageKey.ACTION_BOLD_TIP),
    ITALIC(Group.EMPHASIS, "Shortcut+I", MessageKey.ACTION_ITALIC, MessageKey.ACTION_ITALIC_TIP),
    UNDERLINE(Group.EMPHASIS, "Shortcut+U", MessageKey.ACTION_UNDERLINE, MessageKey.ACTION_UNDERLINE_TIP),
    NOTE(Group.EMPHASIS, null, MessageKey.ACTION_NOTE, MessageKey.ACTION_NOTE_TIP),
    BONEYARD(Group.EMPHASIS, null, MessageKey.ACTION_BONEYARD, MessageKey.ACTION_BONEYARD_TIP),

    HEADING(Group.ELEMENTS, null, MessageKey.ACTION_HEADING, MessageKey.ACTION_HEADING_TIP),
    CHARACTER(Group.ELEMENTS, null, MessageKey.ACTION_CHARACTER, MessageKey.ACTION_CHARACTER_TIP),
    TRANSITION(Group.ELEMENTS, null, MessageKey.ACTION_TRANSITION, MessageKey.ACTION_TRANSITION_TIP),
    CENTERED(Group.ELEMENTS, null, MessageKey.ACTION_CENTERED, MessageKey.ACTION_CENTERED_TIP),
    LYRICS(Group.ELEMENTS, null, MessageKey.ACTION_LYRICS, MessageKey.ACTION_LYRICS_TIP),
    PAGE_BREAK(Group.ELEMENTS, null, MessageKey.ACTION_PAGE_BREAK, MessageKey.ACTION_PAGE_BREAK_TIP),
    /** Every scene without a number of its own gets its counted number written into its heading. */
    FIX_SCENE_NUMBERS(Group.ELEMENTS, null, MessageKey.ACTION_FIX_SCENE_NUMBERS,
            MessageKey.ACTION_FIX_SCENE_NUMBERS_TIP),

    /** Ctrl, not the platform's shortcut key: Cmd+Space opens the search on a Mac. */
    COMPLETE_NAME(Group.EDITOR, "Ctrl+Space", MessageKey.ACTION_COMPLETE_NAME),
    /** The zoom of all editors; with the keypad's keys, too ({@link #KEYPAD_ZOOM}). */
    ZOOM_IN(Group.EDITOR, "Shortcut+Plus", MessageKey.ACTION_ZOOM_IN, MessageKey.ACTION_ZOOM_IN_TIP),
    ZOOM_OUT(Group.EDITOR, "Shortcut+Minus", MessageKey.ACTION_ZOOM_OUT, MessageKey.ACTION_ZOOM_OUT_TIP),
    ZOOM_RESET(Group.EDITOR, "Shortcut+0", MessageKey.ACTION_ZOOM_RESET, MessageKey.ACTION_ZOOM_RESET_TIP),
    /** The search bar. */
    FIND(Group.EDITOR, "Shortcut+F", MessageKey.ACTION_FIND),
    /** Search and replace. */
    FIND_REPLACE(Group.EDITOR, "Shortcut+H", MessageKey.ACTION_FIND_REPLACE),
    /** Enter: a new element, an empty line above it. */
    NEW_ELEMENT(Group.EDITOR, "Enter", MessageKey.ACTION_NEW_ELEMENT),
    /** Shift+Enter: exactly one line break. */
    NEW_LINE(Group.EDITOR, "Shift+Enter", MessageKey.ACTION_NEW_LINE),
    /** Tab in a dialogue: a new line of dialogue, or an empty line to a parenthetical and back. */
    TAB_IN_DIALOGUE(Group.EDITOR, "Tab", MessageKey.ACTION_TAB_IN_DIALOGUE),
    /** The line, or the take in a character line, one up or down. */
    MOVE_UP(Group.EDITOR, "Shortcut+Shift+Up", MessageKey.ACTION_MOVE_UP),
    MOVE_DOWN(Group.EDITOR, "Shortcut+Shift+Down", MessageKey.ACTION_MOVE_DOWN),
    /** The editor one line up or down, the cursor where it is. */
    SCROLL_UP(Group.EDITOR, "Shortcut+Up", MessageKey.ACTION_SCROLL_UP),
    SCROLL_DOWN(Group.EDITOR, "Shortcut+Down", MessageKey.ACTION_SCROLL_DOWN),
    /** The scene or character at the cursor in the script details, as Strg+Klick. */
    SHOW_IN_DETAILS(Group.EDITOR, "Shortcut+Enter", MessageKey.ACTION_SHOW_IN_DETAILS),

    /** The entries of the View menu: show or hide a pane, and the layout as at first. */
    TOOLBAR(Group.VIEW, null, MessageKey.MENU_VIEW_TOOLBAR),
    SEARCH(Group.VIEW, null, MessageKey.MENU_VIEW_SEARCH),
    PREVIEW(Group.VIEW, null, MessageKey.MENU_VIEW_PREVIEW),
    DETAILS(Group.VIEW, null, MessageKey.MENU_VIEW_DETAILS),
    RESET_LAYOUT(Group.VIEW, null, MessageKey.MENU_VIEW_RESET_LAYOUT),

    /** The guide in a window of its own. */
    GUIDE(Group.HELP, "F1", MessageKey.MENU_HELP_GUIDE),
    /** The example script in a new tab. */
    EXAMPLE(Group.HELP, null, MessageKey.MENU_HELP_EXAMPLE),
    WHATS_NEW(Group.HELP, null, MessageKey.MENU_HELP_WHATS_NEW),
    REPORT_PROBLEM(Group.HELP, null, MessageKey.MENU_HELP_REPORT),
    LOG_FOLDER(Group.HELP, null, MessageKey.MENU_HELP_LOG_FOLDER),
    CHECK_UPDATES(Group.HELP, null, MessageKey.MENU_HELP_CHECK_UPDATES),
    ABOUT(Group.HELP, null, MessageKey.MENU_HELP_ABOUT);

    /** Actions on the text of the editor, run by the editor itself ({@code ScriptEditor}). */
    public static final Set<EditorAction> IN_EDITOR = EnumSet.of(NEW_ELEMENT, NEW_LINE, TAB_IN_DIALOGUE, MOVE_UP,
            MOVE_DOWN, SCROLL_UP, SCROLL_DOWN, SHOW_IN_DETAILS);

    /** Plus, minus and 0 of the keypad zoom with the shortcut key, whatever the shortcuts are. */
    public static final Map<KeyCombination, EditorAction> KEYPAD_ZOOM = Map.of(
            KeyCombination.valueOf("Shortcut+Add"), ZOOM_IN,
            KeyCombination.valueOf("Shortcut+Subtract"), ZOOM_OUT,
            new KeyCodeCombination(KeyCode.NUMPAD0, KeyCombination.SHORTCUT_DOWN), ZOOM_RESET);

    /** The section of the list of shortcuts the action is listed in. */
    enum Group {
        FILE(MessageKey.MENU_FILE),
        EMPHASIS(MessageKey.SHORTCUTS_GROUP_EMPHASIS),
        ELEMENTS(MessageKey.SHORTCUTS_GROUP_ELEMENTS),
        EDITOR(MessageKey.SHORTCUTS_GROUP_EDITOR),
        VIEW(MessageKey.MENU_VIEW),
        HELP(MessageKey.MENU_HELP);

        private final MessageKey messageKey;

        Group(MessageKey messageKey) {
            this.messageKey = messageKey;
        }

        public MessageKey messageKey() {
            return messageKey;
        }

        Section section() {
            return new Section(Messages.keyName(this), Messages.get(messageKey));
        }
    }

    private final Group group;
    private final String defaultShortcut;
    private final MessageKey messageKey;
    private final MessageKey tipKey;

    EditorAction(Group group, String defaultShortcut, MessageKey messageKey) {
        this(group, defaultShortcut, messageKey, messageKey);
    }

    EditorAction(Group group, String defaultShortcut, MessageKey messageKey, MessageKey tipKey) {
        this.group = group;
        this.defaultShortcut = defaultShortcut;
        this.messageKey = messageKey;
        this.tipKey = tipKey;
    }

    /** {@code SAVE_AS} is {@code saveAs}: the key of its shortcut in the settings file. */
    @Override
    public String id() {
        return Messages.keyName(this);
    }

    @Override
    public String label() {
        return Messages.withoutEllipsis(messageKey);
    }

    @Override
    public Section section() {
        return group.section();
    }

    @Override
    public Optional<KeyCombination> defaultShortcut() {
        return Optional.ofNullable(defaultShortcut).map(KeyCombination::valueOf);
    }

    /** The actions that type a line break may have Enter alone, and Shift+Enter. */
    @Override
    public boolean takesPlainEnter() {
        return this == NEW_ELEMENT || this == NEW_LINE;
    }

    /** Tab in a dialogue may have Tab alone, which only inserts a tab otherwise. */
    @Override
    public boolean takesPlainTab() {
        return this == TAB_IN_DIALOGUE;
    }

    /** The name of the action: its menu entry in the File and the View menu, else its name in the settings. */
    public MessageKey messageKey() {
        return messageKey;
    }

    /** The tooltip of its button; the name if it has no tooltip of its own. */
    public MessageKey tipKey() {
        return tipKey;
    }
}
