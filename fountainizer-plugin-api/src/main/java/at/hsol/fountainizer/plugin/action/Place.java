package at.hsol.fountainizer.plugin.action;

import at.hsol.fountainizer.plugin.internal.BuiltInPlace;
import at.hsol.fountainizer.plugin.internal.MenuPlace;

/**
 * A place where actions appear (spec 7.2): the places of the editor, which are constants here, and the plugin's own
 * menus and submenus, which {@code ui().addMenu(...)} and {@code ui().addSubmenu(...)} give. An action that is in no
 * menu of the menu bar goes into the "Plugins" menu as well, so that the user finds every action and its shortcut in
 * some menu.
 */
public sealed interface Place permits BuiltInPlace, MenuPlace {

    /** The "File" menu. Plugin entries go at its end, below a line, one block per plugin; so in the other menus. */
    Place FILE_MENU = BuiltInPlace.FILE_MENU;

    /** The "Edit" menu. */
    Place EDIT_MENU = BuiltInPlace.EDIT_MENU;

    /** The "View" menu. */
    Place VIEW_MENU = BuiltInPlace.VIEW_MENU;

    /**
     * The "Plugins" menu. It is shown only when it has entries; a plugin with more than one entry there gets a
     * submenu with its name.
     */
    Place PLUGINS_MENU = BuiltInPlace.PLUGINS_MENU;

    /** The toolbar: buttons in a group of their own at its end. It holds actions, but no submenus. */
    Place TOOLBAR = BuiltInPlace.TOOLBAR;

    /** The menu that opens on a right click in the text. */
    Place EDITOR_CONTEXT_MENU = BuiltInPlace.EDITOR_CONTEXT_MENU;

    /** The menu that opens on a right click on a tab. */
    Place TAB_CONTEXT_MENU = BuiltInPlace.TAB_CONTEXT_MENU;

    /** Whether this place is a menu of the menu bar, or a submenu in one. */
    boolean inMenuBar();
}
