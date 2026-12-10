package at.hsol.fountainizer.ui.editorui.window;

import at.hsol.fountainizer.ui.editorui.details.DetailsView;
import at.hsol.fountainizer.ui.editorui.editor.StatusItem;
import at.hsol.fountainizer.ui.editorui.extension.Blocks;
import at.hsol.fountainizer.ui.editorui.extension.Origin;
import at.hsol.fountainizer.ui.editorui.extension.Register;
import at.hsol.fountainizer.ui.editorui.extension.Registration;
import javafx.beans.property.ReadOnlyIntegerProperty;
import javafx.beans.property.ReadOnlyIntegerWrapper;

import java.util.List;
import java.util.Optional;

/**
 * The places of the windows that can be extended (plugin spec, 7.2), and the actions that can be shown there. There
 * is one for the whole application. The editor adds its own parts first ({@link BuiltInParts}), plugins add theirs
 * after. Each window builds its menus, its toolbar, its panes and its script details from here, and builds them again
 * when something changes; each editor builds the bar under it.
 */
public final class Extensions {

    /** Counts the changes; a window that watches it builds its parts again. */
    private final ReadOnlyIntegerWrapper revision = new ReadOnlyIntegerWrapper();
    private final Register<WindowAction> actions = new Register<>(this::changed);
    private final Menus menus = new Menus(this::changed);
    private final Register<ToolbarEntry> toolbar = new Register<>(this::changed);
    private final Register<StatusItem> statusItems = new Register<>(this::changed);
    private final Register<PaneEntry> panes = new Register<>(this::changed);
    private final Register<DetailsView> detailsViews = new Register<>(this::changed);
    private final Register<SettingsTab> settingsTabs = new Register<>(this::changed);

    /** With the editor's own actions and menus. */
    public static Extensions withBuiltInParts() {
        Extensions extensions = new Extensions();
        BuiltInParts.addTo(extensions);
        return extensions;
    }

    private void changed() {
        revision.set(revision.get() + 1);
    }

    /** Changes whenever something is added or taken away. */
    public ReadOnlyIntegerProperty revisionProperty() {
        return revision.getReadOnlyProperty();
    }

    /**
     * Adds an action. Its shortcut works in every window: as the shortcut of its entry in the menu bar, or, if it
     * has none there, anywhere in the window.
     *
     * @throws IllegalArgumentException if there is already an action with the same id
     */
    public Registration addAction(Origin origin, WindowAction action) {
        if (action(action.command().id()).isPresent()) {
            throw new IllegalArgumentException("There is already an action " + action.command().id());
        }
        return actions.add(origin, action);
    }

    /** All actions, the editor's first. */
    public List<WindowAction> actions() {
        return actions.items();
    }

    public Optional<WindowAction> action(String id) {
        return actions.items().stream().filter(action -> action.command().id().equals(id)).findFirst();
    }

    public Menus menus() {
        return menus;
    }

    /** Adds a button or a line to the toolbar, at the end of the block of {@code origin}. */
    public Registration addToToolbar(Origin origin, ToolbarEntry entry) {
        return toolbar.add(origin, entry);
    }

    /** What the toolbar shows: its entries block by block, with a line between two blocks. */
    public List<ToolbarEntry> toolbar() {
        return Blocks.joinWithLines(toolbar.blocks(), ToolbarEntry.SEPARATOR, ToolbarEntry.Separator.class::isInstance);
    }

    /** The elements at the right of the bar under the editor, the editor's first. */
    public Register<StatusItem> statusItems() {
        return statusItems;
    }

    /** The panes around the editor, the editor's first. */
    public Register<PaneEntry> panes() {
        return panes;
    }

    /** The views of the script details, the editor's first. */
    public Register<DetailsView> detailsViews() {
        return detailsViews;
    }

    /** The tabs of plugins in the settings. */
    public Register<SettingsTab> settingsTabs() {
        return settingsTabs;
    }
}
