package at.hsol.fountainizer.plugin.action;

/**
 * A place where actions appear (spec 7.2). An action that is in no menu of the menu bar goes into the "Plugins" menu
 * as well, so that the user finds every action and its shortcut in some menu.
 */
public enum Place {

    /** The "File" menu. Plugin entries go at its end, below a line, one block per plugin; so in the other menus. */
    FILE_MENU,
    /** The "Edit" menu. */
    EDIT_MENU,
    /** The "View" menu. */
    VIEW_MENU,
    /** The "Plugins" menu. It is shown only when it has entries. */
    PLUGINS_MENU,
    /** The toolbar: buttons in a group of their own at its end. */
    TOOLBAR,
    /** The menu that opens on a right click in the text. */
    EDITOR_CONTEXT_MENU,
    /** The menu that opens on a right click on a tab. */
    TAB_CONTEXT_MENU;

    /** Whether this place is a menu of the menu bar. */
    public boolean inMenuBar() {
        return switch (this) {
            case FILE_MENU, EDIT_MENU, VIEW_MENU, PLUGINS_MENU -> true;
            case TOOLBAR, EDITOR_CONTEXT_MENU, TAB_CONTEXT_MENU -> false;
        };
    }
}
