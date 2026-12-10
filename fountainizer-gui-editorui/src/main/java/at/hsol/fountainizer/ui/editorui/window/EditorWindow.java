package at.hsol.fountainizer.ui.editorui.window;

import at.hsol.fountainizer.ui.editorui.backup.Session;
import at.hsol.fountainizer.ui.editorui.common.MessageKey;
import at.hsol.fountainizer.ui.editorui.common.Messages;
import at.hsol.fountainizer.ui.editorui.common.Symbols;
import at.hsol.fountainizer.ui.editorui.details.ScriptDetailsPane;
import at.hsol.fountainizer.ui.editorui.dock.DockArea;
import at.hsol.fountainizer.ui.editorui.dock.DockBars;
import at.hsol.fountainizer.ui.editorui.dock.DockLayout;
import at.hsol.fountainizer.ui.editorui.dock.DockablePane;
import at.hsol.fountainizer.ui.editorui.dock.ScriptToolbar;
import at.hsol.fountainizer.ui.editorui.dock.TabDragging;
import at.hsol.fountainizer.ui.editorui.editor.EditorZoom;
import at.hsol.fountainizer.ui.editorui.editor.NameCompletion;
import at.hsol.fountainizer.ui.editorui.editor.ScriptEditor;
import at.hsol.fountainizer.ui.editorui.script.ScriptDocument;
import at.hsol.fountainizer.ui.editorui.script.ScriptView;
import at.hsol.fountainizer.ui.editorui.search.FindDialog;
import at.hsol.fountainizer.ui.editorui.search.SearchBar;
import at.hsol.fountainizer.ui.editorui.settings.EditorAction;
import at.hsol.fountainizer.ui.editorui.settings.Shortcuts;
import at.hsol.fountainizer.ui.editorui.theme.Theme;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.beans.property.ReadOnlyStringProperty;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.WeakChangeListener;
import javafx.collections.ListChangeListener;
import javafx.geometry.Bounds;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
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
import javafx.scene.control.TextInputControl;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HeaderBar;
import javafx.scene.layout.HeaderDragType;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.StageStyle;

import java.nio.file.Path;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * A window with scripts in tabs, the panes around them ({@link DockArea}) and the menus. Tabs can be dragged to
 * another window or out of the window ({@link TabDragging}). The preview pane shows the preview of the tab in front.
 * What the File menu does is done by the {@link Workspace}.
 */
public final class EditorWindow {

    private static final double WIDTH = 1400;
    private static final double HEIGHT = 800;

    private final Stage stage;
    private final Workspace workspace;
    private final TabPane tabs = new TabPane();
    /** Above the tabs, for the marker that shows where a dragged tab lands; lets the mouse through. */
    private final Pane dropMarkerLayer = new Pane();
    /** "+" after the last tab: a new script (spec, 4.16). Above the tabs, moved along when they change. */
    private final Button newScript = new Button(Symbols.PLUS);
    /** The editor in the middle, the panes around it (spec, 4.18). */
    private final DockArea dock;
    /** In the preview pane: the preview of the tab in front. */
    private final StackPane previewHolder = new StackPane();
    private final ToggleButton htmlButton = new ToggleButton(Messages.get(MessageKey.PREVIEW_HTML));
    private final ToggleButton pdfButton = new ToggleButton(Messages.get(MessageKey.PREVIEW_PDF));
    /** HTML or PDF, for every tab of the window. */
    private ScriptView.PreviewMode previewMode = ScriptView.PreviewMode.HTML;
    /** The entries of the File menu, to give them the current shortcuts. */
    private final Map<EditorAction, MenuItem> menuItems = new EnumMap<>(EditorAction.class);
    /** Search and replace for the script in front (spec, 4.30); made when first used. */
    private FindDialog find;
    /** The toolbar and the search bar of the window, at its edges or floating (spec, 4.31, 4.32). */
    private final ScriptToolbar toolbar =
            new ScriptToolbar(action -> withSelected(document -> document.run(action)).run());
    private final SearchBar searchBar = new SearchBar();
    private DockBars dockBars;
    /** Documents whose selection the toolbar follows while they are in front; each is asked only once. */
    private final Set<ScriptDocument> emphasisFollowed = Collections.newSetFromMap(new WeakHashMap<>());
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
        newScript.setTooltip(new Tooltip(Messages.get(MessageKey.TAB_NEW_TIP)));
        newScript.setOnAction(event -> workspace.newScript(this));
        StackPane.setAlignment(newScript, Pos.TOP_LEFT);
        newScript.setVisible(false); // until it has its place
        tabs.skinProperty().addListener((observable, oldSkin, skin) -> Platform.runLater(this::followLastTab));

        StackPane content = new StackPane(tabs, emptyHint(), dropMarkerLayer, newScript);
        dock = new DockArea(stage, content);
        dock.add(new DockablePane(DockLayout.PREVIEW, Messages.get(MessageKey.PANE_PREVIEW), previewHolder,
                List.of(htmlButton, pdfButton)));
        ScriptDetailsPane details = new ScriptDetailsPane();
        details.attach(dock);
        dock.add(details.pane());
        previewSwitch();
        dockBars = new DockBars(stage, dock);
        dockBars.add(DockLayout.TOOLBAR, toolbar, EnumSet.allOf(DockLayout.Side.class));
        dockBars.add(DockLayout.SEARCH, searchBar, EnumSet.of(DockLayout.Side.TOP, DockLayout.Side.BOTTOM));
        searchBar.onClosed(() -> dockBars.shownProperty(DockLayout.SEARCH).set(false));
        dockBars.shownProperty(DockLayout.SEARCH).addListener((observable, was, shown) ->
                searchBar.shown(shown, selected().orElse(null)));
        searchBar.shown(dockBars.shownProperty(DockLayout.SEARCH).get(), null);
        toolbar.setEditing(false);
        stage.initStyle(StageStyle.EXTENDED); // the window's own title bar, in the palette's colors (spec, 4.24)
        Scene scene = new Scene(new BorderPane(dockBars.node(), header(menuBar()), null, null, null), WIDTH, HEIGHT);
        stage.setScene(scene);
        useShortcuts(Shortcuts.current());
        Shortcuts.property().addListener(new WeakChangeListener<>(shortcutsChanged));
        showTitle(null);
        tabs.getSelectionModel().selectedItemProperty().addListener((observable, oldTab, newTab) -> {
            showTitle(newTab);
            showPreviewOf(newTab);
            details.follow(newTab == null ? null : ScriptDocument.of(newTab));
            if (newTab != null) {
                ScriptDocument shown = ScriptDocument.of(newTab);
                shown.onShortcutClick((line, column) -> details.reveal(shown, line, column));
            }
            if (find != null) {
                find.follow(newTab == null ? null : ScriptDocument.of(newTab));
            }
            searchBar.follow(newTab == null ? null : ScriptDocument.of(newTab));
            toolbarFollows(newTab == null ? null : ScriptDocument.of(newTab));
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
            Stream<Node> tabHeaders = headers instanceof Parent parent ? parent.getChildrenUnmodifiable().stream()
                    : Stream.empty();
            double lastTabEnd = tabHeaders.filter(Node::isVisible)
                    .mapToDouble(header -> newScript.getParent()
                            .sceneToLocal(header.localToScene(header.getLayoutBounds())).getMaxX())
                    .reduce(headerBounds.getMinX(), Math::max);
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
                while (change.next()) { // how a list change is read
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
        Label title = new Label(Messages.get(MessageKey.EDITOR_EMPTY_TITLE));
        title.getStyleClass().add("empty-hint-title");
        Label text = new Label(Messages.get(MessageKey.EDITOR_EMPTY_TEXT));
        text.getStyleClass().add("empty-hint-text");
        text.setWrapText(true);
        Button create = new Button(Messages.get(MessageKey.EDITOR_EMPTY_NEW));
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

    public TabPane tabPane() {
        return tabs;
    }

    public Pane dropMarkerLayer() {
        return dropMarkerLayer;
    }

    public void show() {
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

    /**
     * Puts the window where it was, on the screen that holds its middle (another one if that screen is unplugged), and
     * moved so far that its title bar is on that screen: a window whose title bar is off the screens can be neither
     * moved nor used.
     */
    void place(Session.Window state) {
        if (state.width() > 0 && state.height() > 0) {
            Rectangle2D area = screenFor(state).getVisualBounds();
            double width = Math.min(state.width(), area.getWidth());
            double height = Math.min(state.height(), area.getHeight());
            stage.setWidth(width);
            stage.setHeight(height);
            stage.setX(Math.clamp(state.x(), area.getMinX(), area.getMaxX() - width));
            stage.setY(Math.clamp(state.y(), area.getMinY(), area.getMaxY() - height));
        }
        stage.setMaximized(state.maximized());
        dock.use(state.layout());
    }

    /** The screen that holds the middle of the window, else the one it overlaps, else the main screen. */
    private static Screen screenFor(Session.Window state) {
        double middleX = state.x() + state.width() / 2;
        double middleY = state.y() + state.height() / 2;
        return Screen.getScreensForRectangle(middleX, middleY, 1, 1).stream().findFirst()
                .or(() -> Screen.getScreensForRectangle(state.x(), state.y(), state.width(), state.height()).stream()
                        .findFirst())
                .orElse(Screen.getPrimary());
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
            stage.setTitle(Messages.get(MessageKey.WINDOW_TITLE_EMPTY));
            return;
        }
        ReadOnlyStringProperty name = ScriptDocument.of(selected).nameProperty();
        stage.titleProperty().bind(
                Bindings.createStringBinding(() -> Messages.get(MessageKey.WINDOW_TITLE, name.get()), name));
    }

    // ---- Menu ----

    private MenuBar menuBar() {
        Menu recent = new Menu(Messages.get(MessageKey.MENU_FILE_RECENT));
        recent.setOnShowing(event -> fillRecentFiles(recent));
        recent.getItems().add(new MenuItem()); // a menu without entries does not open

        Menu file = new Menu(Messages.get(MessageKey.MENU_FILE), null,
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
        CheckMenuItem preview = new CheckMenuItem(Messages.get(MessageKey.MENU_VIEW_PREVIEW));
        preview.selectedProperty().bindBidirectional(dock.shownProperty(DockLayout.PREVIEW));
        CheckMenuItem toolbarShown = new CheckMenuItem(Messages.get(MessageKey.MENU_VIEW_TOOLBAR));
        toolbarShown.selectedProperty().bindBidirectional(dockBars.shownProperty(DockLayout.TOOLBAR));
        CheckMenuItem searchShown = new CheckMenuItem(Messages.get(MessageKey.MENU_VIEW_SEARCH));
        searchShown.selectedProperty().bindBidirectional(dockBars.shownProperty(DockLayout.SEARCH));
        CheckMenuItem details = new CheckMenuItem(Messages.get(MessageKey.MENU_VIEW_DETAILS));
        details.selectedProperty().bindBidirectional(dock.shownProperty(DockLayout.DETAILS));
        MenuItem resetLayout = item(EditorAction.RESET_LAYOUT, () -> dock.use(DockLayout.defaults()));
        // their shortcuts too (spec, 4.45)
        menuItems.put(EditorAction.PREVIEW, preview);
        menuItems.put(EditorAction.TOOLBAR, toolbarShown);
        menuItems.put(EditorAction.SEARCH, searchShown);
        menuItems.put(EditorAction.DETAILS, details);
        Menu view = new Menu(Messages.get(MessageKey.MENU_VIEW), null, toolbarShown, searchShown, preview, details,
                new SeparatorMenuItem(),
                resetLayout);
        Menu edit = new Menu(Messages.get(MessageKey.MENU_EDIT), null,
                clipboardItem(MessageKey.MENU_EDIT_CUT, "Shortcut+X", TextInputControl::cut, ScriptEditor::cut),
                clipboardItem(MessageKey.MENU_EDIT_COPY, "Shortcut+C", TextInputControl::copy, ScriptEditor::copy),
                clipboardItem(MessageKey.MENU_EDIT_PASTE, "Shortcut+V", TextInputControl::paste, ScriptEditor::paste),
                new SeparatorMenuItem(),
                item(EditorAction.FIND_REPLACE, this::openFind));
        return new MenuBar(file, edit, view);
    }

    /**
     * Cut, copy or paste (spec, 4.34) for what has the focus: a text field, else the editor in front. The keys are
     * fixed; the editor and the fields handle them themselves, the menu entry is there when they do not.
     */
    private MenuItem clipboardItem(MessageKey key, String keys, Consumer<TextInputControl> inField,
                                   Consumer<ScriptEditor> inEditor) {
        MenuItem item = new MenuItem(Messages.get(key));
        item.setAccelerator(KeyCombination.valueOf(keys));
        item.setOnAction(event -> {
            Node focused = stage.getScene().getFocusOwner();
            if (focused instanceof TextInputControl field) {
                inField.accept(field);
            } else {
                selected().ifPresent(document -> inEditor.accept(document.editor()));
            }
        });
        return item;
    }

    /** Opens search and replace for the script in front (spec, 4.30). */
    private void openFind() {
        if (find == null) {
            find = new FindDialog(stage);
            find.onHidden(() -> searchBar.paused(false));
        }
        searchBar.paused(true); // the bar stays, but only the dialog marks while it is open
        find.open(selected().orElse(null));
    }

    /** Shows the search bar for the script in front (spec, 4.32). */
    private void openSearchBar() {
        if (find != null) {
            find.close(); // only one of them marks
        }
        dockBars.shownProperty(DockLayout.SEARCH).set(true);
        searchBar.focus(selected().orElse(null));
    }

    /** The toolbar works on {@code document}, the script in front, and shows the emphasis at its cursor. */
    private void toolbarFollows(ScriptDocument document) {
        toolbar.setEditing(document != null);
        if (document == null) {
            toolbar.showEmphasis(Set.of());
            return;
        }
        if (emphasisFollowed.add(document)) {
            document.editor().onSelectionChanged(() -> {
                if (selected().orElse(null) == document) {
                    toolbar.showEmphasis(document.editor().emphasisAtSelection());
                }
            });
        }
        toolbar.showEmphasis(document.editor().emphasisAtSelection());
    }

    private void fillRecentFiles(Menu recent) {
        List<Path> files = workspace.recentFiles();
        if (files.isEmpty()) {
            MenuItem none = new MenuItem(Messages.get(MessageKey.MENU_FILE_RECENT_NONE));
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
    /** What a zoom action does (spec, 4.21); none for other actions. */
    private static Optional<Runnable> zoom(EditorAction action) {
        return Optional.ofNullable(switch (action) {
            case ZOOM_IN -> () -> Theme.useEditorZoom(EditorZoom.larger(Theme.editorZoomProperty().get()));
            case ZOOM_OUT -> () -> Theme.useEditorZoom(EditorZoom.smaller(Theme.editorZoomProperty().get()));
            case ZOOM_RESET -> () -> Theme.useEditorZoom(EditorZoom.DEFAULT);
            default -> null;
        });
    }

    /**
     * What an action does when its shortcut is pressed anywhere in the window: the toolbar actions on the script in
     * front, the search bar (spec, 4.32), the zoom; none for the actions of the menu and of the editor.
     */
    private Optional<Runnable> byAccelerator(EditorAction action) {
        if (action.onScript()) {
            return Optional.of(withSelected(document -> document.run(action)));
        }
        return action == EditorAction.FIND ? Optional.of(this::openSearchBar) : zoom(action);
    }

    private void useShortcuts(Shortcuts shortcuts) {
        menuItems.forEach((action, item) -> item.setAccelerator(shortcuts.of(action).orElse(null))); // null: none
        Map<KeyCombination, Runnable> accelerators = stage.getScene().getAccelerators();
        scriptAccelerators.forEach(accelerators::remove);
        scriptAccelerators.clear();
        Stream.of(EditorAction.values()).forEach(action -> shortcuts.of(action)
                .ifPresent(shortcut -> byAccelerator(action).ifPresent(run -> scriptAccelerators.put(shortcut, run))));
        EditorAction.KEYPAD_ZOOM.forEach((keys, action) ->
                scriptAccelerators.putIfAbsent(keys, zoom(action).orElseThrow()));
        accelerators.putAll(scriptAccelerators);
    }
}
