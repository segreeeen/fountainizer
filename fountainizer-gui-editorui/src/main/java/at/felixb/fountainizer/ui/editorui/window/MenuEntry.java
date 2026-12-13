package at.felixb.fountainizer.ui.editorui.window;

import javafx.scene.control.MenuItem;

import java.util.function.Function;

/** An entry of a menu, as it is kept in {@link Menus}; each window makes its own menu items from it. */
public sealed interface MenuEntry {

    /** A line between entries of one block. Between two blocks the line comes by itself. */
    MenuEntry SEPARATOR = new Separator();

    /** An action: its name and its shortcut, with a check mark if it switches something on and off. */
    record ActionItem(WindowAction action) implements MenuEntry {
    }

    /**
     * A submenu. Its entries are kept under its {@code id} like those of any menu. A submenu without entries is not
     * shown.
     */
    record Submenu(String id, String name) implements MenuEntry {
    }

    /** A line; use {@link #SEPARATOR}. */
    record Separator() implements MenuEntry {
    }

    /**
     * An entry that is more than an action, such as the list of recent files. The editor makes it itself, each time
     * for the window and the script the menu is for; plugins cannot add such entries.
     */
    record Custom(Function<ActionTarget, MenuItem> make) implements MenuEntry {
    }
}
