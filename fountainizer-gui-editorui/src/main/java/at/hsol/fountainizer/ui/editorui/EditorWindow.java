package at.hsol.fountainizer.ui.editorui;

import javafx.beans.binding.Bindings;
import javafx.beans.property.ReadOnlyStringProperty;
import javafx.collections.ListChangeListener;
import javafx.scene.Scene;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.stage.Screen;
import javafx.stage.Stage;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * A window with scripts in tabs and the File menu. Tabs can be dragged to another window or out of the window
 * ({@link TabDragging}). What the menu does is done by the {@link Workspace}.
 */
final class EditorWindow {

    private static final double WIDTH = 1400;
    private static final double HEIGHT = 800;

    private final Stage stage;
    private final Workspace workspace;
    private final TabPane tabs = new TabPane();
    /** Above the tabs, for the marker that shows where a dragged tab lands; lets the mouse through. */
    private final Pane dropMarkerLayer = new Pane();

    EditorWindow(Stage stage, Workspace workspace) {
        this.stage = stage;
        this.workspace = workspace;

        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.ALL_TABS);
        tabs.getTabs().addListener((ListChangeListener<Tab>) change -> {
            if (tabs.getTabs().isEmpty()) {
                workspace.windowEmptied(this);
            }
        });
        dropMarkerLayer.setMouseTransparent(true);
        TabDragging.acceptDrops(this, workspace);

        StackPane content = new StackPane(tabs, dropMarkerLayer);
        Scene scene = new Scene(new BorderPane(content, menuBar(), null, null, null), WIDTH, HEIGHT);
        stage.setScene(scene);
        for (EditorAction action : EditorAction.values()) {
            if (action.shortcut() != null) {
                scene.getAccelerators().put(action.shortcut(), withSelected(document -> document.run(action)));
            }
        }
        showTitle(null);
        tabs.getSelectionModel().selectedItemProperty().addListener((observable, oldTab, newTab) -> {
            showTitle(newTab);
            if (newTab != null) {
                ScriptDocument.of(newTab).requestFocus();
            }
        });
        stage.setOnHidden(event -> workspace.windowClosed(this));
    }

    Stage stage() {
        return stage;
    }

    TabPane tabPane() {
        return tabs;
    }

    Pane dropMarkerLayer() {
        return dropMarkerLayer;
    }

    void show() {
        stage.show();
        selected().ifPresent(ScriptDocument::requestFocus);
    }

    /**
     * Position, size and tabs, to restore them at the next start (spec, 4.8). None if the window holds nothing
     * worth restoring: only the empty script of the start.
     */
    Optional<Session.Window> state() {
        List<ScriptDocument> used = documents().stream().filter(document -> !document.isUnused()).toList();
        if (used.isEmpty()) {
            return Optional.empty();
        }
        int selectedIndex = selected().map(used::indexOf).filter(index -> index >= 0).orElse(0);
        List<Session.Tab> sessionTabs = used.stream()
                .map(document -> new Session.Tab(document.backupKey(), document.file().orElse(null)))
                .toList();
        return Optional.of(new Session.Window(stage.getX(), stage.getY(), stage.getWidth(), stage.getHeight(),
                stage.isMaximized(), selectedIndex, sessionTabs));
    }

    /** Puts the window where it was; the position only if it is still on a screen (one may be unplugged). */
    void place(Session.Window state) {
        if (state.width() > 0 && state.height() > 0) {
            stage.setWidth(state.width());
            stage.setHeight(state.height());
            boolean onAScreen = !Screen.getScreensForRectangle(
                    state.x(), state.y(), state.width(), state.height()).isEmpty();
            if (onAScreen) {
                stage.setX(state.x());
                stage.setY(state.y());
            }
        }
        stage.setMaximized(state.maximized());
    }

    /** Closes the window and its tabs, without asking. */
    void close() {
        stage.close();
    }

    List<ScriptDocument> documents() {
        return tabs.getTabs().stream().map(ScriptDocument::of).toList();
    }

    int indexOf(ScriptDocument document) {
        return tabs.getTabs().indexOf(document.tab());
    }

    /** Adds the script as the last tab and shows it. */
    void add(ScriptDocument document) {
        add(document, tabs.getTabs().size());
    }

    void add(ScriptDocument document, int index) {
        tabs.getTabs().add(Math.max(0, Math.min(index, tabs.getTabs().size())), document.tab());
        select(document);
    }

    /** Adds the script; the selected tab goes away if nobody has used it (the empty script at the start). */
    void addReplacingUnused(ScriptDocument document) {
        Optional<ScriptDocument> unused = selected().filter(ScriptDocument::isUnused);
        add(document);
        unused.ifPresent(workspace::close);
    }

    void remove(ScriptDocument document) {
        tabs.getTabs().remove(document.tab());
    }

    void select(ScriptDocument document) {
        tabs.getSelectionModel().select(document.tab());
        document.requestFocus();
    }

    private Optional<ScriptDocument> selected() {
        return Optional.ofNullable(tabs.getSelectionModel().getSelectedItem()).map(ScriptDocument::of);
    }

    /** The name of the selected script, also when it changes (a placeholder changes while typing). */
    private void showTitle(Tab selected) {
        stage.titleProperty().unbind();
        if (selected == null) {
            stage.setTitle(Messages.get("window.title.empty"));
            return;
        }
        ReadOnlyStringProperty name = ScriptDocument.of(selected).nameProperty();
        stage.titleProperty().bind(Bindings.createStringBinding(() -> Messages.get("window.title", name.get()), name));
    }

    // ---- Menu ----

    private MenuBar menuBar() {
        Menu recent = new Menu(Messages.get("menu.file.recent"));
        recent.setOnShowing(event -> fillRecentFiles(recent));
        recent.getItems().add(new MenuItem()); // a menu without entries does not open

        Menu file = new Menu(Messages.get("menu.file"), null,
                item("menu.file.new", "Shortcut+N", () -> workspace.newScript(this)),
                item("menu.file.open", "Shortcut+O", () -> workspace.open(this)),
                recent,
                new SeparatorMenuItem(),
                item("menu.file.save", "Shortcut+S", withSelected(document -> workspace.save(this, document))),
                item("menu.file.saveAs", "Shortcut+Shift+S",
                        withSelected(document -> workspace.saveAs(this, document))),
                new SeparatorMenuItem(),
                item("menu.file.export", "Shortcut+E", withSelected(document -> workspace.export(this, document))),
                new SeparatorMenuItem(),
                item("menu.file.versions", null, withSelected(document -> workspace.showVersions(this, document))),
                item("menu.file.unsaved", null, () -> workspace.showUnsavedScripts(this)),
                new SeparatorMenuItem(),
                item("menu.file.closeTab", "Shortcut+W", withSelected(workspace::close)),
                new SeparatorMenuItem(),
                item("menu.file.settings", "Shortcut+Comma", () -> workspace.showSettings(this)),
                new SeparatorMenuItem(),
                item("menu.file.quit", "Shortcut+Q", workspace::quit));
        return new MenuBar(file);
    }

    private void fillRecentFiles(Menu recent) {
        List<Path> files = workspace.recentFiles();
        if (files.isEmpty()) {
            MenuItem none = new MenuItem(Messages.get("menu.file.recent.none"));
            none.setDisable(true);
            recent.getItems().setAll(none);
            return;
        }
        recent.getItems().setAll(files.stream().map(path -> {
            MenuItem item = new MenuItem(path.toString());
            item.setMnemonicParsing(false); // "_" in file names stays
            item.setOnAction(event -> workspace.open(this, path));
            return item;
        }).toList());
    }

    private Runnable withSelected(Consumer<ScriptDocument> action) {
        return () -> selected().ifPresent(action);
    }

    private static MenuItem item(String textKey, String accelerator, Runnable action) {
        MenuItem item = new MenuItem(Messages.get(textKey));
        if (accelerator != null) {
            item.setAccelerator(KeyCombination.keyCombination(accelerator));
        }
        item.setOnAction(event -> action.run());
        return item;
    }
}
