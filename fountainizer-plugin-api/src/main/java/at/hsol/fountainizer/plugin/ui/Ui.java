package at.hsol.fountainizer.plugin.ui;

import at.hsol.fountainizer.plugin.Registration;
import at.hsol.fountainizer.plugin.action.Place;

/** What a plugin adds to the windows of the editor (spec 7). */
public interface Ui {

    /**
     * Adds a small element at the right of the bar under the editor (spec 7.4); the editor shows it under every
     * editor and follows its values.
     *
     * @throws IllegalArgumentException if the plugin has an element with the same id already
     */
    Registration addStatusItem(StatusItem item);

    /**
     * Adds a menu to the menu bar (spec 7.2), after "View" and before "Plugins": a place for actions
     * ({@code Action.Builder.showIn}) and submenus. A menu without entries is not shown.
     *
     * @param id   unique among the plugin's menus and submenus; lower-case letters, digits, dots and hyphens
     * @param name the text in the menu bar
     * @throws IllegalArgumentException if the plugin has a menu or submenu with the same id already
     */
    Place addMenu(String id, String name);

    /**
     * Adds a submenu (spec 7.2) at the end of the plugin's entries in {@code inside}: a menu of the editor, one of
     * the plugin's own menus or submenus, or a context menu. A submenu without entries is not shown.
     *
     * @param id   unique among the plugin's menus and submenus; lower-case letters, digits, dots and hyphens
     * @param name the text of its entry
     * @throws IllegalArgumentException if the plugin has a menu or submenu with the same id already, or if
     *                                  {@code inside} is the toolbar
     */
    Place addSubmenu(String id, String name, Place inside);

    /**
     * Adds a pane around the editor (spec 7.3) that shows {@code view}, in every window. It behaves like the
     * editor's own panes: it can be docked at any side, float, be collapsed and hidden, and keeps its place. The menu
     * "View" has an entry to show and hide it. At first it is docked at the right.
     *
     * @throws IllegalArgumentException if the plugin has a pane with the same id already
     */
    PaneHandle addPane(View view);

    /** Shows a notice in the window in front (spec 7.7); it goes away by itself or with a click. */
    void showNotice(NoticeLevel level, String text);
}
