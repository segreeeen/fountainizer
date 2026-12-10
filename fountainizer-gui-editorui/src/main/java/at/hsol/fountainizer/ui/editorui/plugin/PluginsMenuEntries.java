package at.hsol.fountainizer.ui.editorui.plugin;

import at.hsol.fountainizer.ui.editorui.extension.Origin;
import at.hsol.fountainizer.ui.editorui.extension.Registration;
import at.hsol.fountainizer.ui.editorui.window.MenuEntry;
import at.hsol.fountainizer.ui.editorui.window.Menus;
import at.hsol.fountainizer.ui.editorui.window.WindowAction;

import java.util.ArrayList;
import java.util.List;

/**
 * The entries of one plugin in the menu "Plugins" (plugin spec, 7.2): its one action there directly, several in a
 * submenu with the plugin's name. Changed on the JavaFX thread only.
 */
final class PluginsMenuEntries {

    private final Menus menus;
    private final Origin origin;
    private final String submenuId;
    private final String pluginName;
    private final List<WindowAction> actions = new ArrayList<>();
    private final List<Registration> shown = new ArrayList<>();

    PluginsMenuEntries(Menus menus, Origin origin, String pluginName) {
        this.menus = menus;
        this.origin = origin;
        this.submenuId = origin.id(); // plugin.<id>: no other menu has it
        this.pluginName = pluginName;
    }

    /** Adds {@code action}; it is taken away again with the returned registration. */
    Registration add(WindowAction action) {
        actions.add(action);
        show();
        return () -> {
            if (actions.removeIf(existing -> existing == action)) {
                show();
            }
        };
    }

    /** Builds the entries anew: one action directly, more in the plugin's submenu. */
    private void show() {
        shown.reversed().forEach(Registration::close);
        shown.clear();
        if (actions.size() == 1) {
            shown.add(menus.add(origin, Menus.PLUGINS, new MenuEntry.ActionItem(actions.getFirst())));
        } else if (actions.size() > 1) {
            shown.add(menus.add(origin, Menus.PLUGINS, new MenuEntry.Submenu(submenuId, pluginName)));
            actions.forEach(action -> shown.add(menus.add(origin, submenuId, new MenuEntry.ActionItem(action))));
        }
    }
}
