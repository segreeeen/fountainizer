package at.hsol.fountainizer.plugin.internal;

import at.hsol.fountainizer.plugin.action.Place;

/** The places of the editor (spec 7.2); plugins know them as the constants of {@link Place}. */
public enum BuiltInPlace implements Place {
    FILE_MENU,
    EDIT_MENU,
    VIEW_MENU,
    PLUGINS_MENU,
    TOOLBAR,
    EDITOR_CONTEXT_MENU,
    TAB_CONTEXT_MENU;

    @Override
    public boolean inMenuBar() {
        return switch (this) {
            case FILE_MENU, EDIT_MENU, VIEW_MENU, PLUGINS_MENU -> true;
            case TOOLBAR, EDITOR_CONTEXT_MENU, TAB_CONTEXT_MENU -> false;
        };
    }

    /** Whether submenus can go here: into every menu, but not into the toolbar. */
    public boolean isMenu() {
        return this != TOOLBAR;
    }
}
