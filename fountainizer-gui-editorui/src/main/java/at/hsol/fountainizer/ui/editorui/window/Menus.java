package at.hsol.fountainizer.ui.editorui.window;

import at.hsol.fountainizer.ui.editorui.extension.Origin;
import at.hsol.fountainizer.ui.editorui.extension.Register;
import at.hsol.fountainizer.ui.editorui.extension.Registration;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * The menus of the windows (plugin spec, 7.2): the menus of the menu bar with their submenus, and the context menus
 * of the editor and of a tab. Every menu keeps its entries in a {@link Register} under its id, in blocks by origin.
 * The windows build their menus from here.
 */
public final class Menus {

    public static final String FILE = "file";
    public static final String EDIT = "edit";
    public static final String VIEW = "view";
    /** Shown only when it has entries, and always as the last menu of the bar. */
    public static final String PLUGINS = "plugins";
    public static final String EDITOR_CONTEXT = "editorContext";
    public static final String TAB_CONTEXT = "tabContext";

    /** A menu of the menu bar. */
    public record BarMenu(String id, String name) {
    }

    private final Runnable changed;
    private final Register<BarMenu> bar;
    private final Map<String, Register<MenuEntry>> menus = new HashMap<>();

    /** @param changed is called after every change of a menu */
    Menus(Runnable changed) {
        this.changed = changed;
        this.bar = new Register<>(changed);
    }

    /** Adds a menu to the menu bar, at the end of the menus of {@code origin}. */
    public Registration addToBar(Origin origin, String id, String name) {
        return bar.add(origin, new BarMenu(Objects.requireNonNull(id), Objects.requireNonNull(name)));
    }

    /** Adds an entry at the end of the block of {@code origin} in the menu {@code menu}. */
    public Registration add(Origin origin, String menu, MenuEntry entry) {
        return menus.computeIfAbsent(menu, id -> new Register<>(changed)).add(origin, entry);
    }

    /**
     * The menus of the menu bar, in order: the editor's, then those of the plugins, then "Plugins". A menu that
     * would show nothing is left out.
     */
    public List<BarMenu> bar() {
        return bar.items().stream()
                .filter(menu -> !entries(menu.id()).isEmpty())
                .sorted(Comparator.comparing(menu -> menu.id().equals(PLUGINS))) // stable: the rest keep their order
                .toList();
    }

    /**
     * What the menu {@code menu} shows: its entries block by block, with a line between two blocks. Submenus that
     * would show nothing are left out, and so are lines at the start, at the end and right after another line.
     */
    public List<MenuEntry> entries(String menu) {
        return entries(menu, new HashSet<>());
    }

    /** @param open the menus being looked at, so that a submenu inside itself ends the search */
    private List<MenuEntry> entries(String menu, Set<String> open) {
        Register<MenuEntry> register = menus.get(menu);
        if (register == null || !open.add(menu)) {
            return List.of();
        }
        List<MenuEntry> shown = new ArrayList<>();
        for (List<MenuEntry> block : register.blocks()) {
            addLine(shown);
            for (MenuEntry entry : block) {
                if (entry instanceof MenuEntry.Separator) {
                    addLine(shown);
                } else if (!(entry instanceof MenuEntry.Submenu submenu) || !entries(submenu.id(), open).isEmpty()) {
                    shown.add(entry);
                }
            }
        }
        open.remove(menu);
        while (!shown.isEmpty() && shown.getLast() instanceof MenuEntry.Separator) {
            shown.removeLast();
        }
        return List.copyOf(shown);
    }

    /** A line after the entries so far; none at the start and none right after another line. */
    private static void addLine(List<MenuEntry> shown) {
        if (!shown.isEmpty() && !(shown.getLast() instanceof MenuEntry.Separator)) {
            shown.add(MenuEntry.SEPARATOR);
        }
    }
}
