package at.felixb.fountainizer.ui.editorui.window;

import at.felixb.fountainizer.plugin.internal.Scope;
import at.felixb.fountainizer.ui.editorui.AppIcon;
import at.felixb.fountainizer.ui.editorui.backup.Session;
import at.felixb.fountainizer.ui.editorui.common.MessageKey;
import at.felixb.fountainizer.ui.editorui.common.Messages;
import at.felixb.fountainizer.ui.editorui.common.Symbols;
import at.felixb.fountainizer.ui.editorui.details.ScriptDetailsPane;
import at.felixb.fountainizer.ui.editorui.dock.DockArea;
import at.felixb.fountainizer.ui.editorui.dock.DockBars;
import at.felixb.fountainizer.ui.editorui.dock.DockLayout;
import at.felixb.fountainizer.ui.editorui.dock.DockablePane;
import at.felixb.fountainizer.ui.editorui.dock.ScriptToolbar;
import at.felixb.fountainizer.ui.editorui.dock.TabDragging;
import at.felixb.fountainizer.ui.editorui.editor.NameCompletion;
import at.felixb.fountainizer.ui.editorui.editor.ScriptEditor;
import at.felixb.fountainizer.ui.editorui.script.ScriptDocument;
import at.felixb.fountainizer.ui.editorui.script.ScriptView;
import at.felixb.fountainizer.ui.editorui.search.FindDialog;
import at.felixb.fountainizer.ui.editorui.search.SearchBar;
import at.felixb.fountainizer.ui.editorui.settings.EditorAction;
import at.felixb.fountainizer.ui.editorui.settings.Shortcuts;
import at.felixb.fountainizer.ui.editorui.text.EmphasisScanner.Kind;
import at.felixb.fountainizer.ui.editorui.theme.Theme;
import javafx.application.Platform;
import javafx.beans.InvalidationListener;
import javafx.beans.WeakInvalidationListener;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.ReadOnlyStringProperty;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.ObservableValue;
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
import javafx.scene.control.ContextMenu;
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
import javafx.scene.layout.HBox;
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
import java.util.HashSet;
import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import java.util.stream.Collectors;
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
    /** "+" after the last tab: a new script. Above the tabs, moved along when they change. */
    private final Button newScript = new Button(Symbols.PLUS);
    /** The editor in the middle, the panes around it. */
    private final DockArea dock;
    /** Where the values of plugins are shown in this window; closed with the window. */
    private final Scope scope = new Scope(this);
    /** Notices over the editor. */
    private final Notices notices = new Notices();
    /** The preview and the script details, the editor's own panes. */
    private final DockablePane previewPane;
    private final ScriptDetailsPane details;
    /** The ids of the panes in {@link #dock} that came from the {@link Extensions}. */
    private final Set<String> paneIds = new HashSet<>();
    /** In the preview pane: the preview of the tab in front. */
    private final StackPane previewHolder = new StackPane();
    private final ToggleButton htmlButton = new ToggleButton(Messages.get(MessageKey.PREVIEW_HTML));
    private final ToggleButton pdfButton = new ToggleButton(Messages.get(MessageKey.PREVIEW_PDF));
    /** HTML or PDF, for every tab of the window. */
    private ScriptView.PreviewMode previewMode = ScriptView.PreviewMode.HTML;
    /** The menus of the window, built from the {@link Extensions} of the application. */
    private final MenuBar menuBar = new MenuBar();
    /** The entries of the menu bar that are actions, by the id of the action, to give them their shortcuts. */
    private final Map<String, MenuItem> menuItems = new HashMap<>();
    /** Search and replace for the script in front; made when first used. */
    private FindDialog find;
    /** The toolbar and the search bar of the window, at its edges or floating. */
    private final ScriptToolbar toolbar = new ScriptToolbar();
    private final SearchBar searchBar = new SearchBar();
    private DockBars dockBars;
    /** Documents whose selection the toolbar follows while they are in front; each is asked only once. */
    private final Set<ScriptDocument> emphasisFollowed = Collections.newSetFromMap(new WeakHashMap<>());
    /** The emphasis at the cursor of the script in front, for the buttons of the toolbar. */
    private final ObjectProperty<Set<Kind>> emphasis = new SimpleObjectProperty<>(Set.of());
    /** Whether each kind of emphasis applies at the cursor; made once per kind, when first asked for. */
    private final Map<Kind, BooleanBinding> emphasisShown = new EnumMap<>(Kind.class);
    /**
     * The shortcuts of the actions that have no entry in the menu bar (the toolbar, the search bar, the zoom), as
     * put into the scene; replaced when they change.
     */
    private final Map<KeyCombination, Runnable> scriptAccelerators = new HashMap<>();
    /** The shortcuts of the actions that are held; made with the scene. */
    private final HeldShortcuts heldShortcuts;
    /** Held here: the shortcuts know it only weakly, so a closed window can go. */
    private final ChangeListener<Shortcuts> shortcutsChanged = (observable, oldShortcuts, shortcuts) ->
            useShortcuts(shortcuts);
    /** Held here: the extensions know it only weakly, so a closed window can go. */
    private final InvalidationListener extensionsChanged = observable -> buildParts();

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

        StackPane.setAlignment(notices.node(), Pos.BOTTOM_RIGHT);
        StackPane content = new StackPane(tabs, emptyHint(), dropMarkerLayer, newScript, notices.node());
        dock = new DockArea(stage, content);
        previewPane = new DockablePane(DockLayout.PREVIEW, Messages.get(MessageKey.PANE_PREVIEW), previewHolder,
                List.of(htmlButton, pdfButton));
        details = new ScriptDetailsPane(workspace.extensions().detailsViews(), this);
        details.attach(dock);
        showPanes();
        previewSwitch();
        dockBars = new DockBars(stage, dock);
        dockBars.add(DockLayout.TOOLBAR, toolbar, EnumSet.allOf(DockLayout.Side.class));
        dockBars.add(DockLayout.SEARCH, searchBar, EnumSet.of(DockLayout.Side.TOP, DockLayout.Side.BOTTOM));
        searchBar.onClosed(() -> dockBars.shownProperty(DockLayout.SEARCH).set(false));
        dockBars.shownProperty(DockLayout.SEARCH).addListener((observable, was, shown) ->
                searchBar.shown(shown, selected().orElse(null)));
        searchBar.shown(dockBars.shownProperty(DockLayout.SEARCH).get(), null);
        toolbar.setEditing(false);
        stage.initStyle(StageStyle.EXTENDED); // the window's own title bar, in the palette's colors
        Scene scene = new Scene(new BorderPane(dockBars.node(), header(menuBar), null, null, null), WIDTH, HEIGHT);
        stage.setScene(scene);
        heldShortcuts = new HeldShortcuts(scene, stage, () -> ActionTarget.inFront(this));
        buildParts();
        workspace.extensions().revisionProperty().addListener(new WeakInvalidationListener(extensionsChanged));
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
        stage.setOnHidden(event -> {
            workspace.windowClosed(this);
            scope.close();
        });
    }

    public Stage stage() {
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
     * Shown in the middle while no script is open: what to do, and a button for a new script, as the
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
     * Position, size and tabs, to restore them at the next start. None if the window holds nothing
     * worth restoring: only the empty script of the start.
     */
    Optional<Session.Window> state() {
        List<ScriptDocument> used = documents().stream().filter(document -> !document.isUnused()).toList();
        if (used.isEmpty()) {
            return Optional.empty();
        }
        int selectedIndex = selected().map(used::indexOf).filter(index -> index >= 0).orElse(0);
        List<Session.Tab> sessionTabs = used.stream()
                .map(document -> new Session.Tab(document.backupKey(), document.file().orElse(null),
                        document.sourceReference().orElse(null)))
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

    /** Adds the script as a tab at {@code index} and shows it; its context menus work in this window from now on. */
    void add(ScriptDocument document, int index) {
        document.tab().setContextMenu(contextMenu(Menus.TAB_CONTEXT, document));
        document.editor().useContextMenu(contextMenu(Menus.EDITOR_CONTEXT, document));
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

    /** The script in the selected tab; empty without tabs. */
    public Optional<ScriptDocument> selected() {
        return Optional.ofNullable(tabs.getSelectionModel().getSelectedItem()).map(ScriptDocument::of);
    }

    /**
     * The title bar of the window, drawn by the editor: the icon and the menus at the left, the title in the middle,
     * the buttons of the system (minimize, maximize, close) at the right. Dragged at its free space and the title.
     */
    private HeaderBar header(MenuBar menus) {
        Label title = new Label();
        title.textProperty().bind(stage.titleProperty());
        title.getStyleClass().add("window-title");
        HeaderBar.setDragType(title, HeaderDragType.DRAGGABLE_SUBTREE); // with its text, under the mouse
        // on macOS the menus sit at the top of the screen, the menus of the window in front, and windows have no icon
        // in their title bar; elsewhere both are in the window. The menu bar stays in the window on macOS as well,
        // where it takes no room: JavaFX takes the menus for the screen from it.
        HBox left = Shortcuts.onMac() ? new HBox(menus) : new HBox(AppIcon.titleBarIcon(), menus);
        menus.setUseSystemMenuBar(Shortcuts.onMac());
        left.setAlignment(Pos.CENTER_LEFT);
        left.getStyleClass().add("window-header-left");
        HeaderBar header = new HeaderBar(left, title, null);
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

    /**
     * Builds the menus of the menu bar and the toolbar from the {@link Extensions}, again whenever they change, and
     * gives the actions their shortcuts.
     */
    private void buildParts() {
        showPanes();
        toolbar.show(workspace.extensions().toolbar(), this);
        menuItems.clear();
        Menus menus = workspace.extensions().menus();
        menuBar.getMenus().setAll(menus.bar().stream().map(menu -> menu(menu.name(), menu.id())).toList());
        useShortcuts(Shortcuts.current());
    }

    /** A menu of the menu bar, for the script in front. */
    private Menu menu(String name, String id) {
        Menu menu = new Menu(name);
        menu.getItems().setAll(items(id, ActionTarget.inFront(this), true));
        return menu;
    }

    /**
     * The entries of the menu {@code id}, for {@code target}.
     *
     * @param inMenuBar whether they are for the menu bar: only there do the actions get their shortcuts
     */
    private List<MenuItem> items(String id, ActionTarget target, boolean inMenuBar) {
        return workspace.extensions().menus().entries(id).stream().map(entry -> switch (entry) {
            case MenuEntry.ActionItem(WindowAction action) -> actionItem(action, target, inMenuBar);
            case MenuEntry.Submenu(String submenu, String submenuName) -> {
                Menu inner = new Menu(submenuName);
                inner.getItems().setAll(items(submenu, target, inMenuBar));
                yield inner;
            }
            case MenuEntry.Separator separator -> new SeparatorMenuItem();
            case MenuEntry.Custom(var make) -> make.apply(target);
        }).toList();
    }

    /** An action in a menu: with a check mark if it shows a state, such as whether a pane is shown. */
    private MenuItem actionItem(WindowAction action, ActionTarget target, boolean inMenuBar) {
        MenuItem item = action.state(this).<MenuItem>map(state -> checkItem(action.name(), state))
                .orElseGet(() -> new MenuItem(action.name()));
        item.setOnAction(event -> {
            action.run(target);
            if (item instanceof CheckMenuItem checked) { // the state, not the click, says whether it is checked
                action.state(this).ifPresent(state -> checked.setSelected(Boolean.TRUE.equals(state.getValue())));
            }
        });
        action.enabled(target).ifPresent(enabled -> item.disableProperty().bind(
                Bindings.createBooleanBinding(() -> Boolean.FALSE.equals(enabled.getValue()), enabled)));
        if (inMenuBar) {
            menuItems.putIfAbsent(action.command().id(), item); // the shortcut goes to its first entry only
        }
        return item;
    }

    /**
     * The context menu {@code id} for {@code document}: the context menu of its editor or of its tab. It is made again each time it opens, so it has what was added since. Its entries have no shortcuts: those
     * belong to the menu bar.
     */
    private ContextMenu contextMenu(String id, ScriptDocument document) {
        ContextMenu menu = new ContextMenu();
        Runnable fill = () -> menu.getItems().setAll(items(id, ActionTarget.of(this, document), false));
        fill.run(); // a context menu without entries does not open, so it is filled before
        menu.setOnShowing(event -> fill.run());
        return menu;
    }

    /** A menu entry whose check mark follows {@code state}. */
    private static CheckMenuItem checkItem(String name, ObservableValue<Boolean> state) {
        CheckMenuItem checked = new CheckMenuItem(name);
        checked.setSelected(Boolean.TRUE.equals(state.getValue()));
        ChangeListener<Boolean> follow = (observable, was, on) -> checked.setSelected(Boolean.TRUE.equals(on));
        checked.getProperties().put(ChangeListener.class, follow); // kept as long as the entry is there
        state.addListener(new WeakChangeListener<>(follow));
        return checked;
    }

    /**
     * Puts the panes of the {@link Extensions} into the window: those that are new are made and added, those that
     * are gone are taken away. The layout keeps the place of a pane that is gone.
     */
    private void showPanes() {
        List<PaneEntry> entries = workspace.extensions().panes().items();
        Set<String> registered = entries.stream().map(PaneEntry::id).collect(Collectors.toSet());
        List.copyOf(paneIds).stream().filter(id -> !registered.contains(id)).forEach(id -> {
            dock.remove(id);
            paneIds.remove(id);
        });
        entries.stream().filter(entry -> !paneIds.contains(entry.id())).forEach(entry -> {
            DockablePane pane = entry.make().apply(this);
            if (!pane.id().equals(entry.id())) {
                throw new IllegalStateException("The pane " + pane.id() + " was made for " + entry.id());
            }
            dock.add(pane);
            paneIds.add(entry.id());
        });
    }

    DockablePane previewPane() {
        return previewPane;
    }

    DockablePane detailsPane() {
        return details.pane();
    }

    /** The submenu "Zuletzt geöffnet" of the File menu, filled when it opens. */
    MenuItem recentFilesMenu() {
        Menu recent = new Menu(Messages.get(MessageKey.MENU_FILE_RECENT));
        recent.setOnShowing(event -> fillRecentFiles(recent));
        recent.getItems().add(new MenuItem()); // a menu without entries does not open
        return recent;
    }

    /**
     * Cut, copy or paste for what has the focus: a text field, else the editor in front. The keys are
     * fixed; the editor and the fields handle them themselves, the menu entry is there when they do not.
     */
    MenuItem clipboardItem(MessageKey key, String keys, Consumer<TextInputControl> inField,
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

    /** Opens search and replace for the script in front. */
    void openFind() {
        if (find == null) {
            find = new FindDialog(stage);
            find.onHidden(() -> searchBar.paused(false));
        }
        searchBar.paused(true); // the bar stays, but only the dialog marks while it is open
        find.open(selected().orElse(null));
    }

    /** Shows the search bar for the script in front. */
    void openSearchBar() {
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
            emphasis.set(Set.of());
            return;
        }
        if (emphasisFollowed.add(document)) {
            document.editor().onSelectionChanged(() -> {
                if (selected().orElse(null) == document) {
                    emphasis.set(document.editor().emphasisAtSelection());
                }
            });
        }
        emphasis.set(document.editor().emphasisAtSelection());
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

    /** Whether {@code kind} of emphasis applies at the cursor of the script in front. */
    ObservableValue<Boolean> emphasisShown(Kind kind) {
        return emphasisShown.computeIfAbsent(kind,
                shown -> Bindings.createBooleanBinding(() -> emphasis.get().contains(shown), emphasis));
    }

    Workspace workspace() {
        return workspace;
    }

    /** Where the values of plugins are shown in this window. */
    public Scope scope() {
        return scope;
    }

    /** Shows a short notice at the lower right of the window. */
    public void showNotice(Notices.Level level, String text) {
        notices.show(level, text);
    }

    /** Shows a notice with a link that runs {@code action}. */
    public void showNotice(Notices.Level level, String text, String actionText, Runnable action) {
        notices.show(level, text, actionText, action);
    }

    /** Opens {@code address} in the browser of the system. */
    public void showAddress(URI address) {
        workspace.showAddress(address);
    }

    /** Whether the pane with this id ({@link DockLayout}) is shown in the window. */
    public BooleanProperty paneShownProperty(String id) {
        return dock.shownProperty(id);
    }

    /** Whether the bar with this id ({@link DockLayout}) is shown in the window. */
    BooleanProperty barShownProperty(String id) {
        return dockBars.shownProperty(id);
    }

    /** Puts the panes and bars where they were at first. */
    void resetLayout() {
        dock.use(DockLayout.defaults());
    }

    /**
     * Gives the actions their shortcuts: an action with an entry in the menu bar as the shortcut of that
     * entry, any other one in the whole window. An action that is held gets its shortcut from
     * {@link HeldShortcuts}. Completing a name asks {@link Shortcuts#current()} itself ({@link NameCompletion}).
     */
    private void useShortcuts(Shortcuts shortcuts) {
        Map<KeyCombination, Runnable> accelerators = stage.getScene().getAccelerators();
        scriptAccelerators.forEach(accelerators::remove);
        scriptAccelerators.clear();
        ActionTarget inFront = ActionTarget.inFront(this); // asks for the script in front when an action runs
        Map<KeyCombination, WindowAction> held = new HashMap<>();
        for (WindowAction action : workspace.extensions().actions()) {
            Optional<KeyCombination> shortcut = shortcuts.of(action.command());
            MenuItem item = menuItems.get(action.command().id());
            if (item != null) {
                // for one that is held, the menu only shows the keys: HeldShortcuts catches them first
                item.setAccelerator(shortcut.orElse(null)); // null: none
            }
            if (action.isHeld()) {
                shortcut.ifPresent(keys -> held.put(keys, action));
            } else if (item == null) {
                shortcut.ifPresent(keys -> scriptAccelerators.put(keys, () -> action.run(inFront)));
            }
        }
        heldShortcuts.use(held);
        EditorAction.KEYPAD_ZOOM.forEach((keys, zoom) -> workspace.extensions().action(zoom.id())
                .ifPresent(action -> scriptAccelerators.putIfAbsent(keys, () -> action.run(inFront))));
        accelerators.putAll(scriptAccelerators);
    }
}
