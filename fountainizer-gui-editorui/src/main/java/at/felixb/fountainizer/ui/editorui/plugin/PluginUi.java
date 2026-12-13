package at.felixb.fountainizer.ui.editorui.plugin;

import at.felixb.fountainizer.plugin.Registration;
import at.felixb.fountainizer.plugin.Variable;
import at.felixb.fountainizer.plugin.action.Place;
import at.felixb.fountainizer.plugin.component.Component;
import at.felixb.fountainizer.plugin.internal.MenuPlace;
import at.felixb.fountainizer.plugin.internal.Scope;
import at.felixb.fountainizer.plugin.internal.Values;
import at.felixb.fountainizer.plugin.ui.NoticeLevel;
import at.felixb.fountainizer.plugin.ui.PaneHandle;
import at.felixb.fountainizer.plugin.ui.ProgressHandle;
import at.felixb.fountainizer.plugin.ui.StatusItem;
import at.felixb.fountainizer.plugin.ui.Ui;
import at.felixb.fountainizer.plugin.ui.View;
import at.felixb.fountainizer.ui.editorui.common.Icon;
import at.felixb.fountainizer.ui.editorui.common.MessageKey;
import at.felixb.fountainizer.ui.editorui.common.Messages;
import at.felixb.fountainizer.ui.editorui.details.DetailsContent;
import at.felixb.fountainizer.ui.editorui.details.DetailsView;
import at.felixb.fountainizer.ui.editorui.dock.DockablePane;
import at.felixb.fountainizer.ui.editorui.theme.Theme;
import at.felixb.fountainizer.ui.editorui.window.EditorWindow;
import at.felixb.fountainizer.ui.editorui.window.MenuEntry;
import at.felixb.fountainizer.ui.editorui.window.Notices;
import at.felixb.fountainizer.ui.editorui.window.PaneEntry;
import at.felixb.fountainizer.ui.editorui.window.SettingsTab;
import at.felixb.fountainizer.ui.editorui.window.WindowAction;

import javafx.application.Platform;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextInputDialog;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.stage.DirectoryChooser;
import javafx.stage.FileChooser;

import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;
/**
 * What one plugin shows in the windows: its menus and submenus, its panes, elements of the bar under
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
    /** The ids of the plugin's views in the script details, as the editor knows them. */
    private final Set<String> viewIds = ConcurrentHashMap.newKeySet();
    /** Counts the progress shown, to give each its own id in the bar. */
    private final AtomicInteger progressCount = new AtomicInteger();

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
        return new MenuPlace(menuId, inside.isInMenuBar());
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
        at.felixb.fountainizer.ui.editorui.editor.StatusItem shown =
                new at.felixb.fountainizer.ui.editorui.editor.StatusItem(id, scope -> node(scope, item));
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
            ComponentNodes nodes = new ComponentNodes(plugin, window).in(view.name());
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
    public Registration addDetailsView(View view) {
        String viewId = "plugin." + plugin.info().id() + "." + Objects.requireNonNull(view).id();
        if (!viewIds.add(viewId)) {
            throw new IllegalArgumentException("The plugin has a view " + view.id() + " already");
        }
        Supplier<Node> icon = view.icon().<Supplier<Node>>map(symbol -> () -> ComponentNodes.draw(symbol))
                .orElse(Icon.PLUGIN::node);
        DetailsView shown = new DetailsView(viewId, view.name(), icon, pane -> {
            ComponentNodes nodes = new ComponentNodes(plugin, pane.window()).in(view.name());
            Node content = nodes.build(view.component());
            return new DetailsContent() {
                @Override
                public Node node() {
                    return content;
                }

                @Override
                public void dispose() {
                    nodes.dispose();
                }
            };
        });
        Registration added = plugin.parts().add(() -> plugin.extensions().detailsViews().add(plugin.origin(), shown));
        return () -> {
            added.close();
            viewIds.remove(viewId);
        };
    }

    @Override
    public Registration addSettingsTab(String name, Component content) {
        Objects.requireNonNull(content);
        SettingsTab tab = new SettingsTab(Objects.requireNonNull(name), window -> {
            ComponentNodes nodes = ComponentNodes.holdingBack(plugin, window).in(name);
            Node node = nodes.build(content);
            ScrollPane scroll = new ScrollPane(node);
            scroll.setFitToWidth(true);
            scroll.getStyleClass().add("plugin-scroll");
            return new SettingsTab.Page() {
                @Override
                public Node node() {
                    return scroll;
                }

                @Override
                public void commit() {
                    nodes.commit();
                }

                @Override
                public boolean changed() {
                    return nodes.changed();
                }

                @Override
                public void dispose() {
                    nodes.dispose();
                }
            };
        });
        return plugin.parts().add(() -> plugin.extensions().settingsTabs().add(plugin.origin(), tab));
    }

    // ---- Dialogs: shown in the window in front, answered on the plugin's thread ----

    @Override
    public CompletableFuture<Boolean> confirm(String question) {
        Objects.requireNonNull(question);
        return ask(false, window -> {
            Alert alert = new Alert(Alert.AlertType.CONFIRMATION, null, ButtonType.YES, ButtonType.NO);
            alert.initOwner(window.stage());
            alert.setTitle(plugin.info().name());
            alert.setHeaderText(question);
            Theme.openAtContentSize(alert);
            return alert.showAndWait().filter(ButtonType.YES::equals).isPresent();
        });
    }

    @Override
    public CompletableFuture<Optional<String>> askForText(String question, String suggestion) {
        Objects.requireNonNull(question);
        return ask(Optional.empty(), window -> {
            TextInputDialog dialog = new TextInputDialog(Objects.requireNonNullElse(suggestion, ""));
            dialog.initOwner(window.stage());
            dialog.setTitle(plugin.info().name());
            dialog.setHeaderText(question);
            Theme.openAtContentSize(dialog);
            return dialog.showAndWait();
        });
    }

    @Override
    public CompletableFuture<Boolean> showDialog(String title, Component content) {
        Objects.requireNonNull(title);
        Objects.requireNonNull(content);
        return ask(false, window -> {
            ComponentNodes nodes = ComponentNodes.holdingBack(plugin, window).in(title);
            try {
                Dialog<ButtonType> dialog = new Dialog<>();
                dialog.initOwner(window.stage());
                dialog.setTitle(title);
                dialog.getDialogPane().setContent(nodes.build(content));
                dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
                dialog.setResizable(true);
                Theme.openAtContentSize(dialog);
                boolean ok = dialog.showAndWait().filter(ButtonType.OK::equals).isPresent();
                if (ok) {
                    nodes.commit();
                }
                return ok;
            } finally {
                nodes.dispose();
            }
        });
    }

    @Override
    public CompletableFuture<Optional<Path>> chooseFile(String title) {
        Objects.requireNonNull(title);
        return chooseFile(title, List.of(), null);
    }

    @Override
    public CompletableFuture<Optional<Path>> chooseFile(String title, String filterName, String... extensions) {
        Objects.requireNonNull(title);
        Objects.requireNonNull(filterName);
        List<String> patterns = Stream.of(extensions).map(extension -> "*." + extension).toList();
        if (patterns.isEmpty()) {
            throw new IllegalArgumentException("A filter needs at least one extension");
        }
        return chooseFile(title, patterns, filterName);
    }

    private CompletableFuture<Optional<Path>> chooseFile(String title, List<String> patterns, String filterName) {
        return ask(Optional.empty(), window -> {
            FileChooser chooser = new FileChooser();
            chooser.setTitle(title);
            if (filterName != null) {
                chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(filterName, patterns));
            }
            return Optional.ofNullable(chooser.showOpenDialog(window.stage())).map(File::toPath);
        });
    }

    @Override
    public CompletableFuture<Optional<Path>> chooseFolder(String title) {
        Objects.requireNonNull(title);
        return ask(Optional.empty(), window -> {
            DirectoryChooser chooser = new DirectoryChooser();
            chooser.setTitle(title);
            return Optional.ofNullable(chooser.showDialog(window.stage())).map(File::toPath);
        });
    }

    /**
     * Asks in the window in front, on the JavaFX thread, and answers on the plugin's thread. Without a window, or
     * if asking fails, the answer is {@code without}; a failure is also shown as an error of the plugin.
     */
    private <T> CompletableFuture<T> ask(T without, Function<EditorWindow, T> asking) {
        CompletableFuture<T> answer = new CompletableFuture<>();
        Platform.runLater(() -> {
            T result = without;
            try {
                result = plugin.sources().frontWindow().map(asking).orElse(without);
            } catch (RuntimeException e) {
                plugin.showNotice(Notices.Level.ERROR, Messages.get(MessageKey.PLUGIN_ERROR, plugin.info().name(),
                        e.getClass().getSimpleName() + ": " + e.getMessage()));
            }
            T given = result;
            plugin.thread().execute(() -> answer.complete(given));
        });
        return answer;
    }

    // ---- Progress ----

    @Override
    public ProgressHandle showProgress(String title) {
        return progress(Objects.requireNonNull(title), null);
    }

    @Override
    public ProgressHandle showProgress(String title, Runnable onCancel) {
        return progress(Objects.requireNonNull(title), Objects.requireNonNull(onCancel));
    }

    /** Shows the progress at the right of the bar under every editor, until it is closed. */
    private ProgressHandle progress(String title, Runnable onCancel) {
        Variable<String> text = Values.variable(plugin.thread(), "");
        Variable<Double> done = Values.variable(plugin.thread(), ProgressHandle.UNKNOWN);
        AtomicBoolean cancelled = new AtomicBoolean();
        String id = "plugin." + plugin.info().id() + ".progress." + progressCount.incrementAndGet();
        at.felixb.fountainizer.ui.editorui.editor.StatusItem shown =
                new at.felixb.fountainizer.ui.editorui.editor.StatusItem(id, scope -> {
                    Label titleLabel = new Label(title);
                    Label textLabel = new Label();
                    ProgressBar bar = new ProgressBar(ProgressBar.INDETERMINATE_PROGRESS);
                    HBox box = new HBox(titleLabel, textLabel, bar);
                    box.getStyleClass().addAll("plugin-progress-item", "plugin-gap-small");
                    box.setAlignment(Pos.CENTER_LEFT);
                    // the variables outlive the bar: what follows them stops with the bar's scope
                    scope.closeWith(OnFx.follow(scope.live(text),
                            shownText -> textLabel.setText(Objects.toString(shownText, ""))));
                    scope.closeWith(OnFx.follow(scope.live(done), value -> bar.setProgress(value == null || value < 0
                            ? ProgressBar.INDETERMINATE_PROGRESS : Math.min(value, 1))));
                    if (onCancel != null) {
                        Button cancel = new Button(null, Icon.CROSS.node());
                        cancel.getStyleClass().add("plugin-progress-cancel");
                        cancel.setTooltip(new Tooltip(Messages.get(MessageKey.PLUGIN_PROGRESS_CANCEL)));
                        cancel.setOnAction(event -> {
                            if (cancelled.compareAndSet(false, true)) {
                                plugin.thread().execute(onCancel);
                            }
                            cancel.setDisable(true);
                        });
                        box.getChildren().add(cancel);
                    }
                    return box;
                });
        Registration added = plugin.parts().add(() -> plugin.extensions().statusItems().add(plugin.origin(), shown));
        return new ProgressHandle() {
            @Override
            public void setText(String newText) {
                text.set(newText);
            }

            @Override
            public void setDone(double newDone) {
                done.set(newDone);
            }

            @Override
            public boolean isCancelled() {
                return cancelled.get();
            }

            @Override
            public void close() {
                added.close();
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
