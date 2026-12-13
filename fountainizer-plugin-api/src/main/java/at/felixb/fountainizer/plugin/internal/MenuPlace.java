package at.felixb.fountainizer.plugin.internal;

import at.felixb.fountainizer.plugin.action.Place;

import java.util.Objects;

/**
 * A menu of a plugin: in the menu bar, or a submenu in some menu. The editor makes it.
 *
 * @param id        the menu's id in the editor, {@code plugin.<plugin-id>.<id>}
 * @param inMenuBar whether it is in the menu bar, itself or inside a menu there
 */
public record MenuPlace(String id, boolean inMenuBar) implements Place {

    public MenuPlace {
        Objects.requireNonNull(id);
    }

    @Override
    public boolean isInMenuBar() {
        return inMenuBar;
    }
}
