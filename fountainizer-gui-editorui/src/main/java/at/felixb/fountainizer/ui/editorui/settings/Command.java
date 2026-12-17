package at.felixb.fountainizer.ui.editorui.settings;

import javafx.scene.input.KeyCombination;

import java.util.Optional;

/**
 * Something the user can do and give a shortcut. Today these are the editor's own actions
 * ({@link EditorAction}); with plugins, their actions are commands too. {@link Shortcuts} keeps the shortcut of every
 * command by its {@link #id()}, so that a command does not need to be a constant of an enum.
 */
public interface Command {

    /**
     * The command's name in the settings file: {@code saveAs} for the editor's own commands,
     * {@code plugin.<plugin-id>.<action-id>} for a plugin's. It never changes, so that a saved shortcut keeps
     * belonging to its command.
     */
    String id();

    /** The command's name in the list of shortcuts: as in the menu, but without "…". */
    String label();

    /** The section of the list of shortcuts the command is listed in. */
    Section section();

    /** The shortcut the command has until the user changes it; empty if it has none. */
    Optional<KeyCombination> defaultShortcut();

    /**
     * Whether Enter alone, and Shift+Enter, may be the command's shortcut. Only the commands that type a line break
     * may have them; for every other command they would get in the way of typing.
     */
    default boolean takesPlainEnter() {
        return false;
    }

    /**
     * Whether Tab alone may be the command's shortcut. Only a command for the lines of the text may have it: in the
     * text it would otherwise insert a tab.
     */
    default boolean takesPlainTab() {
        return false;
    }

    /**
     * A section of the list of shortcuts, with its title: "File", "Emphasis" … for the editor's own commands, one
     * section per plugin.
     *
     * @param id    tells sections apart, also when two have the same title
     * @param title shown above the commands of the section
     */
    record Section(String id, String title) {
    }
}
