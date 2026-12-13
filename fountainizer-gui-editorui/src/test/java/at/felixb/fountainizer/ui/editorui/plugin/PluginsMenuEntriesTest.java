package at.felixb.fountainizer.ui.editorui.plugin;

import at.felixb.fountainizer.ui.editorui.extension.Origin;
import at.felixb.fountainizer.ui.editorui.extension.Registration;
import at.felixb.fountainizer.ui.editorui.settings.Command;
import at.felixb.fountainizer.ui.editorui.window.Extensions;
import at.felixb.fountainizer.ui.editorui.window.MenuEntry;
import at.felixb.fountainizer.ui.editorui.window.Menus;
import at.felixb.fountainizer.ui.editorui.window.WindowAction;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The menu "Plugins": one action of a plugin directly, several in its submenu. */
class PluginsMenuEntriesTest {

    private final Menus menus = Extensions.withBuiltInParts().menus();
    private final PluginsMenuEntries entries = new PluginsMenuEntries(menus, Origin.plugin("sounds"), "Sounds");

    private static WindowAction action(String id) {
        Command command = new PluginCommand("plugin.sounds." + id, id, new Command.Section("plugin.sounds",
                "Sounds"), Optional.empty());
        return WindowAction.running(command, id, target -> {
        });
    }

    private static List<String> names(List<MenuEntry> entries) {
        return entries.stream().map(entry -> switch (entry) {
            case MenuEntry.ActionItem item -> item.action().name();
            case MenuEntry.Submenu submenu -> "[" + submenu.name() + "]";
            default -> "?";
        }).toList();
    }

    @Test
    void oneActionIsInTheMenuItself() {
        entries.add(action("insert"));

        assertEquals(List.of("insert"), names(menus.entries(Menus.PLUGINS)));
    }

    @Test
    void severalActionsAreInASubmenuWithTheNameOfThePlugin() {
        entries.add(action("insert"));
        Registration second = entries.add(action("play"));

        assertEquals(List.of("[Sounds]"), names(menus.entries(Menus.PLUGINS)));
        assertEquals(List.of("insert", "play"), names(menus.entries("plugin.sounds")));

        second.close();

        assertEquals(List.of("insert"), names(menus.entries(Menus.PLUGINS)));
    }

    @Test
    void withoutActionsTheMenuIsNotThere() {
        Registration only = entries.add(action("insert"));

        only.close();

        assertEquals(List.of(), names(menus.entries(Menus.PLUGINS)));
        assertEquals(List.of(), menus.bar().stream().filter(menu -> menu.id().equals(Menus.PLUGINS)).toList());
    }
}
