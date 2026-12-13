package at.felixb.fountainizer.plugin.internal;

import at.felixb.fountainizer.plugin.action.Place;

/** The places of the editor; plugins know them as the constants of {@link Place}. */
public enum BuiltInPlace implements Place {
    FILE_MENU,
    EDIT_MENU,
    VIEW_MENU,
    PLUGINS_MENU,
    TOOLBAR,
    EDITOR_CONTEXT_MENU,
    TAB_CONTEXT_MENU;

    @Override
    public boolean isInMenuBar() {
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
