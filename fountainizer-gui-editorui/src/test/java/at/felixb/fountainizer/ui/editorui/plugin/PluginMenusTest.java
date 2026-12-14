package at.felixb.fountainizer.ui.editorui.plugin;

import at.felixb.fountainizer.plugin.action.BuiltInAction;
import at.felixb.fountainizer.plugin.action.Place;
import at.felixb.fountainizer.plugin.internal.MenuPlace;
import at.felixb.fountainizer.ui.editorui.extension.Origin;
import at.felixb.fountainizer.ui.editorui.settings.Command;
import at.felixb.fountainizer.ui.editorui.settings.EditorAction;
import at.felixb.fountainizer.ui.editorui.window.Extensions;
import at.felixb.fountainizer.ui.editorui.window.MenuEntry;
import at.felixb.fountainizer.ui.editorui.window.Menus;
import at.felixb.fountainizer.ui.editorui.window.WindowAction;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Where the menu entries of a plugin go, and the editor's actions it can start. */
class PluginMenusTest {

    private final Menus menus = Extensions.withBuiltInParts().menus();
    private final Origin origin = Origin.plugin("sounds");
    private final PluginMenus pluginMenus = new PluginMenus(menus, origin, "Sounds");

    private static MenuEntry action(String id) {
        Command command = new PluginCommand("plugin.sounds." + id, id, new Command.Section("plugin.sounds",
                "Sounds"), Optional.empty());
        return new MenuEntry.ActionItem(WindowAction.running(command, id, target -> {
        }));
    }

    private static List<String> names(List<MenuEntry> entries) {
        return entries.stream().map(entry -> switch (entry) {
            case MenuEntry.ActionItem item -> item.action().name();
            case MenuEntry.Submenu submenu -> "[" + submenu.name() + "]";
            case MenuEntry.Separator separator -> "-";
            case MenuEntry.Custom custom -> "custom";
        }).toList();
    }

    private List<String> last(String menu) {
        List<String> names = names(menus.entries(menu));
        return names.subList(names.lastIndexOf("-") + 1, names.size());
    }

    @Test
    void anEntryInAMenuOfTheEditorComesAtItsEndAfterALine() {
        pluginMenus.add(Place.VIEW_MENU, action("insert"));

        List<String> view = names(menus.entries(Menus.VIEW));
        assertEquals(List.of("-", "insert"), view.subList(view.size() - 2, view.size()));
    }

    @Test
    void anOwnMenuInTheBarWithASubmenu() {
        menus.addToBar(origin, "plugin.sounds.sounds", "Sounds");
        Place ownMenu = new MenuPlace("plugin.sounds.sounds", true);
        pluginMenus.add(ownMenu, action("insert"));
        pluginMenus.add(ownMenu, new MenuEntry.Submenu("plugin.sounds.more", "More"));
        pluginMenus.add(new MenuPlace("plugin.sounds.more", true), action("play"));

        assertEquals(List.of("file", "edit", "view", "plugin.sounds.sounds", "help"),
                menus.bar().stream().map(Menus.BarMenu::id).toList());
        assertEquals(List.of("insert", "[More]"), names(menus.entries("plugin.sounds.sounds")));
        assertEquals(List.of("play"), names(menus.entries("plugin.sounds.more")));
    }

    @Test
    void anOwnMenuWithoutEntriesIsNotShown() {
        menus.addToBar(origin, "plugin.sounds.sounds", "Sounds");
        pluginMenus.add(new MenuPlace("plugin.sounds.sounds", true), new MenuEntry.Submenu("plugin.sounds.more",
                "More"));

        assertEquals(List.of("file", "edit", "view", "help"), menus.bar().stream().map(Menus.BarMenu::id).toList());
    }

    @Test
    void aSubmenuInThePluginsMenuCountsAsAnEntry() {
        pluginMenus.add(Place.PLUGINS_MENU, action("insert"));
        pluginMenus.add(Place.PLUGINS_MENU, new MenuEntry.Submenu("plugin.sounds.more", "More"));
        pluginMenus.add(new MenuPlace("plugin.sounds.more", true), action("play"));

        assertEquals(List.of("[Sounds]"), names(menus.entries(Menus.PLUGINS)));
        assertEquals(List.of("insert", "[More]"), names(menus.entries("plugin.sounds")));
    }

    @Test
    void contextMenusTakeSubmenusTooButTheToolbarIsNoMenu() {
        pluginMenus.add(Place.EDITOR_CONTEXT_MENU, new MenuEntry.Submenu("plugin.sounds.more", "More"));
        pluginMenus.add(new MenuPlace("plugin.sounds.more", false), action("play"));

        assertEquals(List.of("[More]"), last(Menus.EDITOR_CONTEXT));
        assertThrows(IllegalArgumentException.class, () -> pluginMenus.add(Place.TOOLBAR, action("insert")));
    }

    @Test
    void theEditorsActionsAreTheBuiltInActions() {
        assertEquals(Arrays.stream(EditorAction.values()).map(EditorAction::id).toList(),
                Arrays.stream(BuiltInAction.values()).map(BuiltInAction::id).toList());
        for (BuiltInAction action : BuiltInAction.values()) {
            assertEquals(action.id(), PluginActions.editorAction(action).id());
        }
    }
}
