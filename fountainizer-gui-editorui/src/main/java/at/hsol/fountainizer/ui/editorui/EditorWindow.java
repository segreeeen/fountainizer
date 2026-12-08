package at.hsol.fountainizer.ui.editorui;

import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.beans.property.ReadOnlyStringProperty;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.WeakChangeListener;
import javafx.collections.ListChangeListener;
import javafx.geometry.Bounds;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckMenuItem;
import javafx.scene.control.Label;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HeaderBar;
import javafx.scene.layout.HeaderDragType;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.StageStyle;

import java.nio.file.Path;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * A window with scripts in tabs, the panes around them ({@link DockArea}) and the menus. Tabs can be dragged to
 * another window or out of the window ({@link TabDragging}). The preview pane shows the preview of the tab in front.
 * What the File menu does is done by the {@link Workspace}.
 */
final class EditorWindow {

    private static final double WIDTH = 1400;
    private static final double HEIGHT = 800;

    private final Stage stage;
    private final Workspace workspace;
    private final TabPane tabs = new TabPane();
    /** Above the tabs, for the marker that shows where a dragged tab lands; lets the mouse through. */
    private final Pane dropMarkerLayer = new Pane();
    /** "+" after the last tab: a new script (spec, 4.16). Above the tabs, moved along when they change. */
    private final Button newScript = new Button("+");
    /** The editor in the middle, the panes around it (spec, 4.18). */
    private final DockArea dock;
    /** In the preview pane: the preview of the tab in front. */
    private final StackPane previewHolder = new StackPane();
    private final ToggleButton htmlButton = new ToggleButton(Messages.get("preview.html"));
    private final ToggleButton pdfButton = new ToggleButton(Messages.get("preview.pdf"));
    /** HTML or PDF, for every tab of the window. */
    private ScriptView.PreviewMode previewMode = ScriptView.PreviewMode.HTML;
    /** The entries of the File menu, to give them the current shortcuts. */
    private final Map<EditorAction, MenuItem> menuItems = new EnumMap<>(EditorAction.class);
    /** Search and replace for the script in front (spec, 4.30); made when first used. */
    private FindDialog find;
    /** The shortcuts of the toolbar actions and the zoom, as put into the scene; replaced when they change. */
    private final Map<KeyCombination, Runnable> scriptAccelerators = new HashMap<>();
    /** Held here: the shortcuts know it only weakly, so a closed window can go. */
    private final ChangeListener<Shortcuts> shortcutsChanged = (observable, oldShortcuts, shortcuts) ->
            useShortcuts(shortcuts);

    EditorWindow(Stage stage, Workspace workspace) {
        this.stage = stage;
        this.workspace = workspace;

        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.ALL_TABS);
        tabs.getStyleClass().add("script-tabs");
        tabs.getTabs().addListener((ListChangeListener<Tab>) change -> {
            if (tabs.getTabs().isEmpty()) {
                workspace.windowEmptied(this);
            }
        });
        dropMarkerLayer.setMouseTransparent(true);
        TabDragging.acceptDrops(this, workspace);

        newScript.getStyleClass().add("new-script-button");
        newScript.setFocusTraversable(false);
        newScript.setTooltip(new Tooltip(Messages.get("tab.new.tip")));
        newScript.setOnAction(event -> workspace.newScript(this));
        StackPane.setAlignment(newScript, Pos.TOP_LEFT);
        newScript.setVisible(false); // until it has its place
        tabs.skinProperty().addListener((observable, oldSkin, skin) -> Platform.runLater(this::followLastTab));

        StackPane content = new StackPane(tabs, emptyHint(), dropMarkerLayer, newScript);
        dock = new DockArea(stage, content);
        dock.add(new DockablePane(DockLayout.PREVIEW, Messages.get("pane.preview"), previewHolder,
                List.of(htmlButton, pdfButton)));
        ScriptDetailsPane details = new ScriptDetailsPane();
        details.attach(dock);
        dock.add(details.pane());
        previewSwitch();
        stage.initStyle(StageStyle.EXTENDED); // the window's own title bar, in the palette's colors (spec, 4.24)
        Scene scene = new Scene(new BorderPane(dock.node(), header(menuBar()), null, null, null), WIDTH, HEIGHT);
        stage.setScene(scene);
        useShortcuts(Shortcuts.current());
        Shortcuts.property().addListener(new WeakChangeListener<>(shortcutsChanged));
        showTitle(null);
        tabs.getSelectionModel().selectedItemProperty().addListener((observable, oldTab, newTab) -> {
            showTitle(newTab);
            showPreviewOf(newTab);
            details.follow(newTab == null ? null : ScriptDocument.of(newTab));
            if (find != null) {
                find.follow(newTab == null ? null : ScriptDocument.of(newTab));
            }
            if (newTab != null) {
                ScriptDocument.of(newTab).requestFocus();
            }
        });
        stage.setOnHidden(event -> workspace.windowClosed(this));
    }

    Stage stage() {
        return stage;
    }

    /** The preview pane shows the preview of the tab in front; nothing without tabs. */
    private void showPreviewOf(Tab selected) {
        if (selected == null) {
            previewHolder.getChildren().clear();
            return;
        }
        ScriptDocument document = ScriptDocument.of(selected);
        document.showPreview(previewMode);
        previewHolder.getChildren().setAll(document.previewNode()); // taken from the window it was in before
    }

    /** HTML or PDF in the header of the preview pane: for the tab in front, and the others when they come. */
    private void previewSwitch() {
        ToggleGroup group = new ToggleGroup();
        htmlButton.setToggleGroup(group);
        pdfButton.setToggleGroup(group);
        htmlButton.setSelected(true);
        htmlButton.setFocusTraversable(false);
        pdfButton.setFocusTraversable(false);
        htmlButton.setOnAction(event -> showPreview(ScriptView.PreviewMode.HTML));
        pdfButton.setOnAction(event -> showPreview(ScriptView.PreviewMode.PDF));
        // a toggle group allows "nothing selected"; the preview always shows one of the two
        group.selectedToggleProperty().addListener((observable, oldToggle, newToggle) -> {
            if (newToggle == null) {
                oldToggle.setSelected(true);
            }
        });
    }

    private void showPreview(ScriptView.PreviewMode mode) {
        previewMode = mode;
        (mode == ScriptView.PreviewMode.HTML ? htmlButton : pdfButton).setSelected(true);
        selected().ifPresent(document -> document.showPreview(mode));
    }

    /**
     * Keeps the "+" right of the last tab header, in the middle of the header area. When the headers fill the
     * area, it stays at its right end, in the room editor.css keeps free there.
     */
    private void followLastTab() {
        Node headers = tabs.lookup(".headers-region");
        Node area = tabs.lookup(".tab-header-area");
        if (headers == null || area == null) {
            return;
        }
        Runnable place = () -> {
            Bounds headerBounds = newScript.getParent().sceneToLocal(headers.localToScene(headers.getLayoutBounds()));
            Bounds areaBounds = newScript.getParent().sceneToLocal(area.localToScene(area.getLayoutBounds()));
            double width = newScript.prefWidth(-1);
            double height = newScript.prefHeight(-1);
            // the right edge of the last tab header, not of the region of the headers: that one does not always
            // shrink when a tab is closed
            double lastTabEnd = headerBounds.getMinX();
            if (headers instanceof Parent parent) {
                for (Node header : parent.getChildrenUnmodifiable()) {
                    if (header.isVisible()) {
                        Bounds bounds = newScript.getParent()
                                .sceneToLocal(header.localToScene(header.getLayoutBounds()));
                        lastTabEnd = Math.max(lastTabEnd, bounds.getMaxX());
                    }
                }
            }
            double x = Math.min(lastTabEnd + 2, areaBounds.getMaxX() - width - 2);
            newScript.setTranslateX(Math.max(areaBounds.getMinX(), x));
            newScript.setTranslateY(headerBounds.getMinY() + Math.max(0, (headerBounds.getHeight() - height) / 2));
            newScript.setVisible(true);
        };
        headers.boundsInParentProperty().addListener((observable, oldBounds, bounds) -> place.run());
        if (headers instanceof Parent parent) { // every tab header that moves or changes its width, closing ones too
            ChangeListener<Bounds> moved = (observable, oldBounds, bounds) -> place.run();
            parent.getChildrenUnmodifiable().forEach(header -> header.boundsInParentProperty().addListener(moved));
            parent.getChildrenUnmodifiable().addListener((ListChangeListener<Node>) change -> {
                while (change.next()) {
                    change.getRemoved().forEach(header -> header.boundsInParentProperty().removeListener(moved));
                    change.getAddedSubList().forEach(header -> header.boundsInParentProperty().addListener(moved));
                }
                place.run();
            });
        }
        area.layoutBoundsProperty().addListener((observable, oldBounds, bounds) -> place.run());
        place.run();
    }

    /**
     * Shown in the middle while no script is open (spec, 4.29): what to do, and a button for a new script, as the
     * "+" does.
     */
    private Node emptyHint() {
        Label title = new Label(Messages.get("editor.empty.title"));
        title.getStyleClass().add("empty-hint-title");
        Label text = new Label(Messages.get("editor.empty.text"));
        text.getStyleClass().add("empty-hint-text");
        text.setWrapText(true);
        Button create = new Button(Messages.get("editor.empty.new"));
        create.getStyleClass().add("empty-hint-button");
        create.setDefaultButton(false);
        create.setOnAction(event -> workspace.newScript(this));
        VBox hint = new VBox(title, text, create);
        hint.getStyleClass().add("empty-hint");
        hint.setAlignment(Pos.CENTER);
        hint.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        hint.visibleProperty().bind(Bindings.isEmpty(tabs.getTabs()));
        hint.managedProperty().bind(hint.visibleProperty());
        return hint;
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
                stage.isMaximized(), selectedIndex, sessionTabs, dock.layout()));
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
        dock.use(state.layout());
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
    /**
     * The title bar of the window, drawn by the editor (spec, 4.24): the menus at the left, the title in the middle,
     * the buttons of the system (minimize, maximize, close) at the right. Dragged at its free space and the title.
     */
    private HeaderBar header(MenuBar menus) {
        Label title = new Label();
        title.textProperty().bind(stage.titleProperty());
        title.getStyleClass().add("window-title");
        HeaderBar.setDragType(title, HeaderDragType.DRAGGABLE_SUBTREE); // with its text, under the mouse
        HeaderBar header = new HeaderBar(menus, title, null);
        header.getStyleClass().add("window-header");
        Theme.colorSystemButtons(stage);
        return header;
    }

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
                item(EditorAction.NEW, () -> workspace.newScript(this)),
                item(EditorAction.OPEN, () -> workspace.open(this)),
                recent,
                new SeparatorMenuItem(),
                item(EditorAction.SAVE, withSelected(document -> workspace.save(this, document))),
                item(EditorAction.SAVE_AS, withSelected(document -> workspace.saveAs(this, document))),
                new SeparatorMenuItem(),
                item(EditorAction.EXPORT, withSelected(document -> workspace.export(this, document))),
                item(EditorAction.PROPERTIES, withSelected(document -> workspace.showProperties(this, document))),
                new SeparatorMenuItem(),
                item(EditorAction.VERSIONS, withSelected(document -> workspace.showVersions(this, document))),
                item(EditorAction.UNSAVED, () -> workspace.showUnsavedScripts(this)),
                new SeparatorMenuItem(),
                item(EditorAction.CLOSE_TAB, withSelected(workspace::close)),
                new SeparatorMenuItem(),
                item(EditorAction.SETTINGS, () -> workspace.showSettings(this)),
                new SeparatorMenuItem(),
                item(EditorAction.QUIT, workspace::quit));
        CheckMenuItem preview = new CheckMenuItem(Messages.get("menu.view.preview"));
        preview.selectedProperty().bindBidirectional(dock.shownProperty(DockLayout.PREVIEW));
        CheckMenuItem details = new CheckMenuItem(Messages.get("menu.view.details"));
        details.selectedProperty().bindBidirectional(dock.shownProperty(DockLayout.DETAILS));
        MenuItem resetLayout = new MenuItem(Messages.get("menu.view.resetLayout"));
        resetLayout.setOnAction(event -> dock.use(DockLayout.defaults()));
        Menu view = new Menu(Messages.get("menu.view"), null, preview, details, new SeparatorMenuItem(),
                resetLayout);
        Menu edit = new Menu(Messages.get("menu.edit"), null,
                item(EditorAction.FIND, this::openFind));
        return new MenuBar(file, edit, view);
    }

    /** Opens search and replace for the script in front (spec, 4.30). */
    private void openFind() {
        if (find == null) {
            find = new FindDialog(stage);
        }
        find.open(selected().orElse(null));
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

    private MenuItem item(EditorAction action, Runnable run) {
        MenuItem item = new MenuItem(Messages.get(action.messageKey()));
        item.setOnAction(event -> run.run());
        menuItems.put(action, item);
        return item;
    }

    /**
     * Gives the menu entries and the toolbar actions their shortcuts (spec, 4.13). Completing a name asks
     * {@link Shortcuts#current()} itself ({@link NameCompletion}).
     */
    /** What a zoom action does (spec, 4.21); null for other actions. */
    private static Runnable zoom(EditorAction action) {
        return switch (action) {
            case ZOOM_IN -> () -> Theme.useEditorZoom(EditorZoom.larger(Theme.editorZoomProperty().get()));
            case ZOOM_OUT -> () -> Theme.useEditorZoom(EditorZoom.smaller(Theme.editorZoomProperty().get()));
            case ZOOM_RESET -> () -> Theme.useEditorZoom(EditorZoom.DEFAULT);
            default -> null;
        };
    }

    private void useShortcuts(Shortcuts shortcuts) {
        menuItems.forEach((action, item) -> item.setAccelerator(shortcuts.of(action)));
        Map<KeyCombination, Runnable> accelerators = stage.getScene().getAccelerators();
        scriptAccelerators.forEach(accelerators::remove);
        scriptAccelerators.clear();
        for (EditorAction action : EditorAction.values()) {
            KeyCombination shortcut = shortcuts.of(action);
            if (action.onScript() && shortcut != null) {
                scriptAccelerators.put(shortcut, withSelected(document -> document.run(action)));
            } else if (zoom(action) != null && shortcut != null) {
                scriptAccelerators.put(shortcut, zoom(action));
            }
        }
        EditorAction.KEYPAD_ZOOM.forEach((keys, action) -> scriptAccelerators.putIfAbsent(keys, zoom(action)));
        accelerators.putAll(scriptAccelerators);
    }
}
