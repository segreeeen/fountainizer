package at.hsol.fountainizer.ui.editorui.plugin;

import at.hsol.fountainizer.plugin.action.Place;
import at.hsol.fountainizer.plugin.internal.BuiltInPlace;
import at.hsol.fountainizer.plugin.internal.MenuPlace;
import at.hsol.fountainizer.ui.editorui.extension.Origin;
import at.hsol.fountainizer.ui.editorui.extension.Registration;
import at.hsol.fountainizer.ui.editorui.window.MenuEntry;
import at.hsol.fountainizer.ui.editorui.window.Menus;

/**
 * Puts the menu entries of one plugin, its actions and submenus, into the menu a {@link Place} names (plugin spec,
 * 7.2): into a menu of the editor at the end, in the plugin's block; into the menu "Plugins" through
 * {@link PluginsMenuEntries}; into the plugin's own menus by their ids. On the JavaFX thread only.
 */
final class PluginMenus {

    private final Menus menus;
    private final Origin origin;
    private final PluginsMenuEntries pluginsMenu;

    PluginMenus(Menus menus, Origin origin, String pluginName) {
        this.menus = menus;
        this.origin = origin;
        this.pluginsMenu = new PluginsMenuEntries(menus, origin, pluginName);
    }

    /**
     * Adds {@code entry} to the menu of {@code place}.
     *
     * @throws IllegalArgumentException if the place is the toolbar, which is no menu
     */
    Registration add(Place place, MenuEntry entry) {
        return switch (place) {
            case BuiltInPlace builtIn -> switch (builtIn) {
                case FILE_MENU -> menus.add(origin, Menus.FILE, entry);
                case EDIT_MENU -> menus.add(origin, Menus.EDIT, entry);
                case VIEW_MENU -> menus.add(origin, Menus.VIEW, entry);
                case PLUGINS_MENU -> pluginsMenu.add(entry);
                case EDITOR_CONTEXT_MENU -> menus.add(origin, Menus.EDITOR_CONTEXT, entry);
                case TAB_CONTEXT_MENU -> menus.add(origin, Menus.TAB_CONTEXT, entry);
                case TOOLBAR -> throw new IllegalArgumentException("The toolbar is not a menu");
            };
            case MenuPlace menu -> menus.add(origin, menu.id(), entry);
        };
    }
}
