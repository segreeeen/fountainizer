package at.hsol.fountainizer.ui.editorui.plugin;

import at.hsol.fountainizer.plugin.Registration;
import at.hsol.fountainizer.plugin.action.Place;
import at.hsol.fountainizer.plugin.internal.MenuPlace;
import at.hsol.fountainizer.plugin.internal.Scope;
import at.hsol.fountainizer.plugin.ui.NoticeLevel;
import at.hsol.fountainizer.plugin.ui.PaneHandle;
import at.hsol.fountainizer.plugin.ui.StatusItem;
import at.hsol.fountainizer.plugin.ui.Ui;
import at.hsol.fountainizer.plugin.ui.View;
import at.hsol.fountainizer.ui.editorui.dock.DockablePane;
import at.hsol.fountainizer.ui.editorui.window.MenuEntry;
import at.hsol.fountainizer.ui.editorui.window.Notices;
import at.hsol.fountainizer.ui.editorui.window.PaneEntry;
import at.hsol.fountainizer.ui.editorui.window.WindowAction;
import javafx.application.Platform;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.scene.Node;
import javafx.scene.control.Label;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * What one plugin shows in the windows (plugin spec, 7): its menus and submenus, its panes, elements of the bar under
 * each editor, and notices. The
 * texts of an element are computed for the script of its editor, on the plugin's thread, and shown on the JavaFX
 * thread.
 */
final class PluginUi implements Ui {

    private final RunningPlugin plugin;
    /** The ids of the plugin's menus and submenus, as the editor knows them; called from the plugin's thread. */
    private final Set<String> menuIds = ConcurrentHashMap.newKeySet();
    /** The ids of the plugin's panes, as the editor knows them. */
    private final Set<String> paneIds = ConcurrentHashMap.newKeySet();

    PluginUi(RunningPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public Place addMenu(String id, String name) {
        Objects.requireNonNull(name);
        String menuId = newMenuId(id);
        plugin.parts().add(() -> plugin.extensions().menus().addToBar(plugin.origin(), menuId, name));
        return new MenuPlace(menuId, true);
    }

    @Override
    public Place addSubmenu(String id, String name, Place inside) {
        Objects.requireNonNull(name);
        if (Objects.requireNonNull(inside) == Place.TOOLBAR) {
            throw new IllegalArgumentException("A submenu cannot go into the toolbar");
        }
        String menuId = newMenuId(id);
        plugin.parts().add(() -> plugin.menus().add(inside, new MenuEntry.Submenu(menuId, name)));
        return new MenuPlace(menuId, inside.inMenuBar());
    }

    /** {@code plugin.<plugin-id>.<id>}, which no menu of the editor or of another plugin has. */
    private String newMenuId(String id) {
        if (!Objects.requireNonNull(id).matches("[a-z0-9.\\-]+")) {
            throw new IllegalArgumentException(
                    "The menu id '" + id + "' may only have lower-case letters, digits, dots and hyphens");
        }
        String menuId = "plugin." + plugin.info().id() + "." + id;
        if (!menuIds.add(menuId)) {
            throw new IllegalArgumentException("The plugin has a menu " + id + " already");
        }
        return menuId;
    }

    @Override
    public Registration addStatusItem(StatusItem item) {
        Objects.requireNonNull(item);
        String id = "plugin." + plugin.info().id() + "." + item.id();
        at.hsol.fountainizer.ui.editorui.editor.StatusItem shown =
                new at.hsol.fountainizer.ui.editorui.editor.StatusItem(id, scope -> node(scope, item));
        return plugin.parts().add(() -> plugin.extensions().statusItems().add(plugin.origin(), shown));
    }

    /** The element in the bar of one editor: hidden until it is known whether it is shown, and what. */
    private static Node node(Scope scope, StatusItem item) {
        Label label = new Label();
        label.getStyleClass().add("plugin-status-item");
        label.setVisible(false);
        label.setManaged(false);
        OnFx.follow(scope.live(item.text()), text -> label.setText(Objects.toString(text, "")));
        OnFx.follow(scope.live(item.visible()), visible -> {
            label.setVisible(Boolean.TRUE.equals(visible));
            label.setManaged(Boolean.TRUE.equals(visible));
        });
        return label;
    }

    @Override
    public PaneHandle addPane(View view) {
        String paneId = "plugin." + plugin.info().id() + "." + Objects.requireNonNull(view).id();
        if (!paneIds.add(paneId)) {
            throw new IllegalArgumentException("The plugin has a pane " + view.id() + " already");
        }
        PaneEntry entry = new PaneEntry(paneId, window -> {
            ComponentNodes nodes = new ComponentNodes(plugin, window);
            DockablePane pane = new DockablePane(paneId, view.name(), nodes.build(view.component()), List.of());
            pane.onRemoved(nodes::dispose);
            return pane;
        });
        // the entry in the menu "View" that shows and hides it, like those of the editor's own panes
        WindowAction showing = WindowAction.switching(
                new PluginCommand(paneId, view.name(), plugin.section(), Optional.empty()), view.name(),
                window -> Optional.ofNullable(window.paneShownProperty(paneId))
                        .orElseGet(SimpleBooleanProperty::new)); // until the window has made the pane
        Registration added = plugin.parts().add(() -> {
            var pane = plugin.extensions().panes().add(plugin.origin(), entry);
            var menuEntry = plugin.menus().add(Place.VIEW_MENU, new MenuEntry.ActionItem(showing));
            return () -> {
                menuEntry.close();
                pane.close();
            };
        });
        return new PaneHandle() {
            @Override
            public void show() {
                setShown(true);
            }

            @Override
            public void hide() {
                setShown(false);
            }

            private void setShown(boolean shown) {
                Platform.runLater(() -> plugin.sources().frontWindow()
                        .map(window -> window.paneShownProperty(paneId))
                        .ifPresent(property -> property.set(shown)));
            }

            @Override
            public void close() {
                added.close();
                paneIds.remove(paneId);
            }
        };
    }

    @Override
    public void showNotice(NoticeLevel level, String text) {
        plugin.showNotice(switch (Objects.requireNonNull(level)) {
            case INFO -> Notices.Level.INFO;
            case WARNING -> Notices.Level.WARNING;
            case ERROR -> Notices.Level.ERROR;
        }, Objects.requireNonNull(text));
    }
}
