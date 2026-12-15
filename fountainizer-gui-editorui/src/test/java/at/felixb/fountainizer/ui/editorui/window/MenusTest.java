package at.felixb.fountainizer.ui.editorui.window;

import at.felixb.fountainizer.ui.editorui.extension.Origin;
import at.felixb.fountainizer.ui.editorui.settings.EditorAction;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MenusTest {

    private static final Origin PLUGIN = Origin.plugin("sounds");
    private static final MenuEntry SAVE = action(EditorAction.SAVE);
    private static final MenuEntry OPEN = action(EditorAction.OPEN);
    private static final MenuEntry QUIT = action(EditorAction.QUIT);

    private final Menus menus = new Menus(() -> { });

    private static MenuEntry action(EditorAction action) {
        return new MenuEntry.ActionItem(WindowAction.running(action, action.label(), window -> { }));
    }

    @Test
    void aLineSeparatesTheBlocks() {
        menus.add(PLUGIN, Menus.FILE, QUIT);
        menus.add(Origin.EDITOR, Menus.FILE, SAVE);
        menus.add(Origin.EDITOR, Menus.FILE, OPEN);

        assertEquals(List.of(SAVE, OPEN, MenuEntry.SEPARATOR, QUIT), menus.entries(Menus.FILE));
    }

    @Test
    void linesAreNeitherAtTheEdgesNorDoubled() {
        menus.add(Origin.EDITOR, Menus.FILE, MenuEntry.SEPARATOR);
        menus.add(Origin.EDITOR, Menus.FILE, SAVE);
        menus.add(Origin.EDITOR, Menus.FILE, MenuEntry.SEPARATOR);
        menus.add(PLUGIN, Menus.FILE, MenuEntry.SEPARATOR);
        menus.add(PLUGIN, Menus.FILE, OPEN);
        menus.add(PLUGIN, Menus.FILE, MenuEntry.SEPARATOR);

        assertEquals(List.of(SAVE, MenuEntry.SEPARATOR, OPEN), menus.entries(Menus.FILE));
    }

    @Test
    void aSubmenuWithoutEntriesIsLeftOutWithItsLine() {
        MenuEntry submenu = new MenuEntry.Submenu("plugin.sounds.more", "Mehr");
        menus.add(Origin.EDITOR, Menus.FILE, SAVE);
        menus.add(PLUGIN, Menus.FILE, submenu);

        assertEquals(List.of(SAVE), menus.entries(Menus.FILE));

        menus.add(PLUGIN, "plugin.sounds.more", OPEN);

        assertEquals(List.of(SAVE, MenuEntry.SEPARATOR, submenu), menus.entries(Menus.FILE));
    }

    @Test
    void aSubmenuInsideItselfEnds() {
        menus.add(PLUGIN, "loop", new MenuEntry.Submenu("loop", "Schleife"));

        assertEquals(List.of(), menus.entries("loop"));
    }

    @Test
    void pluginMenusComeAfterTheEditorsAndThePluginsMenuLast() {
        menus.addToBar(Origin.EDITOR, Menus.FILE, "Datei");
        menus.addToBar(Origin.EDITOR, Menus.PLUGINS, "Plugins");
        menus.addToBar(Origin.EDITOR, Menus.VIEW, "Ansicht");
        menus.addToBar(PLUGIN, "plugin.sounds.menu", "Geräusche");
        menus.addToBar(PLUGIN, "plugin.sounds.empty", "Leer");
        for (String menu : List.of(Menus.FILE, Menus.PLUGINS, Menus.VIEW, "plugin.sounds.menu")) {
            menus.add(Origin.EDITOR, menu, SAVE);
        }

        assertEquals(List.of(Menus.FILE, Menus.VIEW, "plugin.sounds.menu", Menus.PLUGINS),
                menus.bar().stream().map(Menus.BarMenu::id).toList());
    }

    @Test
    void theEditorsMenusKeepTheirEntries() {
        Menus builtIn = Extensions.withBuiltInParts().menus();

        assertEquals(List.of(Menus.FILE, Menus.EDIT, Menus.VIEW, Menus.HELP),
                builtIn.bar().stream().map(Menus.BarMenu::id).toList());
        assertEquals(List.of("new", "open", "custom", "-", "save", "saveAs", "-", "export", "properties", "-",
                "versions", "unsaved", "-", "closeTab", "-", "settings", "-", "quit"), names(builtIn, Menus.FILE));
        assertEquals(List.of("custom", "custom", "custom", "-", "findReplace", "-", "fixSceneNumbers"),
                names(builtIn, Menus.EDIT));
        assertEquals(List.of("toolbar", "search", "preview", "details", "-", "resetLayout"),
                names(builtIn, Menus.VIEW));
        assertEquals(List.of("guide", "example", "whatsNew", "-", "reportProblem", "logFolder", "-", "checkUpdates", "about"),
                names(builtIn, Menus.HELP));
    }

    @Test
    void theEditorAndTheTabsHaveTheirContextMenus() {
        Menus builtIn = Extensions.withBuiltInParts().menus();

        assertEquals(List.of("custom", "custom", "custom"), names(builtIn, Menus.EDITOR_CONTEXT));
        assertEquals(List.of("custom", "custom"), names(builtIn, Menus.TAB_CONTEXT));
    }

    @Test
    void everyActionHasItsOwnId() {
        List<WindowAction> actions = Extensions.withBuiltInParts().actions();
        Set<String> ids = new HashSet<>();

        actions.forEach(action -> assertTrue(ids.add(action.command().id()), action.command().id()));
    }

    private static List<String> names(Menus menus, String menu) {
        return menus.entries(menu).stream().map(entry -> switch (entry) {
            case MenuEntry.ActionItem(WindowAction action) -> action.command().id();
            case MenuEntry.Submenu(String id, String name) -> id;
            case MenuEntry.Separator separator -> "-";
            case MenuEntry.Custom custom -> "custom";
        }).toList();
    }
}
