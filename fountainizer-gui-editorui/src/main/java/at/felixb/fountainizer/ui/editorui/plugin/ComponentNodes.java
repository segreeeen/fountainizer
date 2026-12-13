package at.felixb.fountainizer.ui.editorui.plugin;

import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.plugin.Value;
import at.felixb.fountainizer.plugin.Variable;
import at.felixb.fountainizer.plugin.action.Action;
import at.felixb.fountainizer.plugin.action.ActionContext;
import at.felixb.fountainizer.plugin.component.Button;
import at.felixb.fountainizer.plugin.component.Canvas;
import at.felixb.fountainizer.plugin.component.Web;
import at.felixb.fountainizer.plugin.fx.FxSlot;
import at.felixb.fountainizer.plugin.internal.Slotted;
import at.felixb.fountainizer.plugin.component.Checkbox;
import at.felixb.fountainizer.plugin.component.Choice;
import at.felixb.fountainizer.plugin.component.ChoiceField;
import at.felixb.fountainizer.plugin.component.Color;
import at.felixb.fountainizer.plugin.component.Column;
import at.felixb.fountainizer.plugin.component.Component;
import at.felixb.fountainizer.plugin.component.Dot;
import at.felixb.fountainizer.plugin.component.Dynamic;
import at.felixb.fountainizer.plugin.component.FileField;
import at.felixb.fountainizer.plugin.component.FolderField;
import at.felixb.fountainizer.plugin.component.Form;
import at.felixb.fountainizer.plugin.component.Gap;
import at.felixb.fountainizer.plugin.component.Grid;
import at.felixb.fountainizer.plugin.component.Image;
import at.felixb.fountainizer.plugin.component.Item;
import at.felixb.fountainizer.plugin.component.ItemList;
import at.felixb.fountainizer.plugin.component.Level;
import at.felixb.fountainizer.plugin.component.Link;
import at.felixb.fountainizer.plugin.component.NumberField;
import at.felixb.fountainizer.plugin.component.Progress;
import at.felixb.fountainizer.plugin.component.Row;
import at.felixb.fountainizer.plugin.component.Scroll;
import at.felixb.fountainizer.plugin.component.SecretField;
import at.felixb.fountainizer.plugin.component.Section;
import at.felixb.fountainizer.plugin.component.Separator;
import at.felixb.fountainizer.plugin.component.Slider;
import at.felixb.fountainizer.plugin.component.Split;
import at.felixb.fountainizer.plugin.component.Table;
import at.felixb.fountainizer.plugin.component.Text;
import at.felixb.fountainizer.plugin.component.TextArea;
import at.felixb.fountainizer.plugin.component.TextField;
import at.felixb.fountainizer.plugin.component.Toggle;
import at.felixb.fountainizer.plugin.internal.Live;
import at.felixb.fountainizer.plugin.internal.Scope;
import at.felixb.fountainizer.plugin.internal.Shaped;
import at.felixb.fountainizer.plugin.ui.Icon;
import at.felixb.fountainizer.ui.editorui.common.MessageKey;
import at.felixb.fountainizer.ui.editorui.common.Messages;
import at.felixb.fountainizer.ui.editorui.common.Question;
import at.felixb.fountainizer.ui.editorui.details.DetailsList;
import at.felixb.fountainizer.ui.editorui.window.ActionTarget;
import at.felixb.fountainizer.ui.editorui.window.EditorWindow;
import at.felixb.fountainizer.ui.editorui.window.Notices;
import at.felixb.fountainizer.ui.editorui.window.WindowAction;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.ObservableValue;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.SplitPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TitledPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.image.ImageView;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.stage.DirectoryChooser;
import javafx.stage.FileChooser;
import javafx.util.StringConverter;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.math.BigDecimal;
import java.net.URI;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Builds the components of a plugin as JavaFX, in one window, in the look of the editor, and keeps
 * them up to date. Everything shown follows its {@link Value}; every input is written into its {@link Variable} at
 * once. Code of the plugin (clicks, selections, the entries of a context menu) runs on the plugin's thread, never on
 * the JavaFX thread.
 * <p>
 * What is built here follows values through its own {@link Scope}, a part of the window's: {@link #dispose()} stops
 * all of it, and so does closing the window. A {@link Dynamic} builds its content with its own instance, which is
 * disposed when the content is built anew.
 */
final class ComponentNodes {

    private static final String STYLE_PREFIX = "plugin-";
    /** Why a node is greyed out: kept in its properties, see {@link #disableBecause}. */
    private static final Object DISABLED_BECAUSE = new Object();

    private final RunningPlugin plugin;
    private final EditorWindow window;
    private final Scope scope;
    /**
     * For a settings tab or a dialog: what OK does besides giving the settings their new values, such as keeping a
     * secret typed in; shared with the content of a {@link Dynamic}. Null where inputs are used at once.
     */
    private final List<Runnable> commits;
    /** Where the components stand, such as the name of their pane, for the user; empty if not known. */
    private String place = "";

    /** For a part of {@code window} whose inputs are used at once; dispose it when the part goes away. */
    ComponentNodes(RunningPlugin plugin, EditorWindow window) {
        this(plugin, window, window.scope().part(), null);
    }

    /**
     * For a settings tab or a dialog in {@code window}: inputs tied to settings, and secrets, are held back until
     * {@link #commit()}.
     */
    static ComponentNodes holdingBack(RunningPlugin plugin, EditorWindow window) {
        return new ComponentNodes(plugin, window, window.scope().draft(), new ArrayList<>());
    }

    private ComponentNodes(RunningPlugin plugin, EditorWindow window, Scope scope, List<Runnable> commits) {
        this.plugin = plugin;
        this.window = window;
        this.scope = scope;
        this.commits = commits;
    }

    /** Names where the components stand, such as the name of their pane; returns these nodes. */
    ComponentNodes in(String place) {
        this.place = Objects.requireNonNull(place);
        return this;
    }

    /** OK: what was held back is used now. Call on the JavaFX thread. */
    void commit() {
        scope.commit();
        if (commits != null) {
            commits.forEach(Runnable::run);
        }
    }

    /** Whether {@link #commit()} would change a setting: something held back differs from the setting. */
    boolean changed() {
        return scope.changed();
    }

    /**
     * Builds {@code component}. If that fails, such as for a picture that cannot be read, a short error text stands
     * in its place and the plugin's error is shown; the window goes on.
     */
    Node build(Component component) {
        try {
            Node node = node(component);
            node.getStyleClass().add("plugin-component");
            return node;
        } catch (RuntimeException e) {
            plugin.showNotice(Notices.Level.ERROR, Messages.get(MessageKey.PLUGIN_ERROR, plugin.info().name(),
                    e.getClass().getSimpleName() + ": " + e.getMessage()));
            Label failed = new Label(Messages.get(MessageKey.PLUGIN_ERROR, plugin.info().name(), ""));
            failed.getStyleClass().add("plugin-text-error");
            return failed;
        }
    }

    /** Stops everything that follows a value; what was built stays as it is. */
    void dispose() {
        scope.close();
    }

    /** A plugin's symbol, drawn like the editor's own. */
    static Node draw(Icon icon) {
        return at.felixb.fountainizer.ui.editorui.common.Icon.draw(icon.paths().stream()
                .map(path -> new at.felixb.fountainizer.ui.editorui.common.Icon.Part(path.svg(), switch (path.role()) {
                    case FRAME -> at.felixb.fountainizer.ui.editorui.common.Icon.Role.FRAME;
                    case ACCENT -> at.felixb.fountainizer.ui.editorui.common.Icon.Role.ACCENT;
                    case LINE -> at.felixb.fountainizer.ui.editorui.common.Icon.Role.LINE;
                }))
                .toList());
    }

    private Node node(Component component) {
        return switch (component) {
            case Shaped shaped -> shaped(shaped);
            case Column column -> column(column);
            case Row row -> row(row);
            case Grid grid -> grid(grid);
            case Scroll scroll -> scroll(scroll);
            case at.felixb.fountainizer.plugin.component.Tabs tabs -> tabs(tabs);
            case Section section -> section(section);
            case Split split -> split(split);
            case Text text -> text(text);
            case Icon icon -> draw(icon);
            case Dot dot -> dot(dot);
            case Image image -> image(image);
            case Level level -> level(level);
            case Progress progress -> progress(progress);
            case Separator separator -> styled(new javafx.scene.control.Separator(), "separator");
            case Link link -> link(link);
            case Button button -> button(button);
            case Toggle toggle -> toggle(toggle);
            case Checkbox checkbox -> checkbox(checkbox);
            case TextField field -> textField(field);
            case TextArea area -> textArea(area);
            case NumberField field -> numberField(field);
            case Slider slider -> slider(slider);
            case ChoiceField field -> choiceField(field);
            case FileField field -> fileField(field);
            case FolderField field -> folderField(field);
            case SecretField field -> secretField(field);
            case Form form -> form(form);
            case ItemList list -> itemList(list);
            case Table<?> table -> table(table);
            case Canvas canvas -> canvas(canvas);
            case Web web -> web(web);
            case Slotted slotted -> slot(slotted);
            case Dynamic dynamic -> dynamic(dynamic);
        };
    }

    // ---- Following values ----

    /**
     * Calls {@code show} on the JavaFX thread with the value now, if it is known, and with every new one, until the
     * scope is closed. The value now is shown at once, so a component does not flicker when it is first shown.
     */
    private <T> void follow(Value<T> value, Consumer<? super T> show) {
        Live<T> live = scope.live(value);
        if (live.isKnown()) {
            show.accept(live.value());
        }
        scope.closeWith(OnFx.follow(live, show));
    }

    /** Listens to {@code observable} of the editor until the scope is closed. */
    private <T> void listen(ObservableValue<T> observable, ChangeListener<? super T> listener) {
        observable.addListener(listener);
        scope.closeWith(() -> javafx.application.Platform.runLater(() -> observable.removeListener(listener)));
    }

    /** Runs code of the plugin on its thread. */
    private void onPluginThread(Runnable code) {
        plugin.thread().execute(code);
    }

    /**
     * Greys {@code node} out, or not, for one reason; it is greyed out while there is any. A button of an action is
     * greyed out while the action cannot be used, and also while the plugin says so ({@code enabledWhen}).
     */
    @SuppressWarnings("unchecked")
    private static void disableBecause(Node node, Object reason, boolean disabled) {
        Set<Object> reasons = (Set<Object>) node.getProperties().computeIfAbsent(DISABLED_BECAUSE,
                key -> new HashSet<>());
        if (disabled) {
            reasons.add(reason);
        } else {
            reasons.remove(reason);
        }
        node.setDisable(!reasons.isEmpty());
    }

    private static <N extends Node> N styled(N node, String style) {
        node.getStyleClass().add(STYLE_PREFIX + style);
        return node;
    }

    private static String gap(Gap gap) {
        return STYLE_PREFIX + "gap-" + gap.name().toLowerCase(java.util.Locale.ROOT);
    }

    private static String padding(Gap gap) {
        return STYLE_PREFIX + "padding-" + gap.name().toLowerCase(java.util.Locale.ROOT);
    }

    private static boolean grows(Component component) {
        return component instanceof Shaped shaped && shaped.grows();
    }

    /** Lets a node grow beyond the size it wants, for {@code grow()}. */
    private static void unbounded(Node node) {
        if (node instanceof Region region) {
            region.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
        }
    }

    // ---- Shape: grow, visible, enabled ----

    private Node shaped(Shaped shaped) {
        Node node = node(shaped.component());
        if (shaped.grows()) {
            unbounded(node);
        }
        follow(shaped.visible(), visible -> {
            node.setVisible(Boolean.TRUE.equals(visible));
            node.setManaged(Boolean.TRUE.equals(visible));
        });
        Object reason = new Object();
        follow(shaped.enabled(), enabled -> disableBecause(node, reason, !Boolean.TRUE.equals(enabled)));
        return node;
    }

    // ---- Arranging ----

    private Node column(Column column) {
        VBox box = styled(new VBox(), "column");
        box.getStyleClass().addAll(gap(column.gap()), padding(column.padding()));
        box.setAlignment(switch (column.align()) {
            case START -> Pos.TOP_LEFT;
            case CENTER -> Pos.TOP_CENTER;
            case END -> Pos.TOP_RIGHT;
        });
        column.children().forEach(child -> {
            Node node = node(child);
            if (grows(child)) {
                VBox.setVgrow(node, Priority.ALWAYS);
            }
            box.getChildren().add(node);
        });
        return box;
    }

    private Node row(Row row) {
        HBox box = styled(new HBox(), "row");
        box.getStyleClass().addAll(gap(row.gap()), padding(row.padding()));
        box.setAlignment(switch (row.align()) {
            case START -> Pos.TOP_LEFT;
            case CENTER -> Pos.CENTER_LEFT;
            case END -> Pos.BOTTOM_LEFT;
        });
        row.children().forEach(child -> {
            Node node = node(child);
            if (node instanceof javafx.scene.control.Separator separator) {
                separator.setOrientation(Orientation.VERTICAL);
            }
            if (grows(child)) {
                HBox.setHgrow(node, Priority.ALWAYS);
            }
            box.getChildren().add(node);
        });
        return box;
    }

    private Node grid(Grid grid) {
        GridPane pane = styled(new GridPane(), "grid");
        pane.getStyleClass().add(gap(grid.gap()));
        List<Component> children = grid.children();
        for (int i = 0; i < children.size(); i++) {
            Node node = node(children.get(i));
            if (grows(children.get(i))) {
                GridPane.setHgrow(node, Priority.ALWAYS);
            }
            GridPane.setValignment(node, javafx.geometry.VPos.CENTER);
            pane.add(node, i % grid.columns(), i / grid.columns());
        }
        return pane;
    }

    private Node scroll(Scroll scroll) {
        ScrollPane pane = styled(new ScrollPane(node(scroll.content())), "scroll");
        pane.setFitToWidth(true);
        pane.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        return pane;
    }

    private Node tabs(at.felixb.fountainizer.plugin.component.Tabs tabs) {
        TabPane pane = styled(new TabPane(), "tabs");
        pane.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        for (at.felixb.fountainizer.plugin.component.Tabs.Tab tab : tabs.tabs()) {
            pane.getTabs().add(new Tab(tab.name(), node(tab.content())));
        }
        return pane;
    }

    private Node section(Section section) {
        TitledPane pane = styled(new TitledPane(section.heading(), node(section.content())), "section");
        pane.setExpanded(section.isExpanded());
        pane.setAnimated(false);
        return pane;
    }

    private Node split(Split split) {
        SplitPane pane = styled(new SplitPane(node(split.first()), node(split.second())), "split");
        pane.setOrientation(split.isVertical() ? Orientation.VERTICAL : Orientation.HORIZONTAL);
        pane.setDividerPositions(split.position());
        return pane;
    }

    // ---- Showing ----

    private Node text(Text text) {
        Label label = styled(new Label(), "text");
        label.getStyleClass().add(STYLE_PREFIX + "text-" + text.style().name().toLowerCase(java.util.Locale.ROOT));
        label.setWrapText(true);
        label.setMinHeight(Region.USE_PREF_SIZE); // wrapped, it takes the lines it needs instead of cutting them
        follow(text.text(), shown -> label.setText(Objects.toString(shown, "")));
        return label;
    }

    private Node dot(Dot dot) {
        Circle circle = styled(new Circle(5), "dot");
        follow(dot.color(), color -> fill(circle, color));
        return circle;
    }

    /** Fills {@code circle} with {@code color}; a color of the palette follows the palette. */
    private static void fill(Circle circle, Color color) {
        if (color == null) {
            circle.setStyle(null);
            circle.setFill(javafx.scene.paint.Color.TRANSPARENT);
        } else if (color.paletteRole().isPresent()) {
            circle.setStyle("-fx-fill: -fe-" + color.paletteRole().get() + ";");
        } else {
            circle.setStyle(null);
            circle.setFill(javafx.scene.paint.Color.web(color.toString()));
        }
    }

    private Node image(Image image) {
        javafx.scene.image.Image read = new javafx.scene.image.Image(new ByteArrayInputStream(image.data()));
        if (read.isError()) {
            throw new IllegalArgumentException("The picture cannot be read", read.getException());
        }
        ImageView view = styled(new ImageView(read), "image");
        view.setPreserveRatio(true);
        return view;
    }

    private Node level(Level level) {
        ProgressBar bar = styled(new ProgressBar(0), "level");
        follow(level.level(), value -> bar.setProgress(value == null ? 0 : Math.clamp(value, 0, 1)));
        return bar;
    }

    private Node progress(Progress progress) {
        ProgressBar bar = styled(new ProgressBar(0), "progress");
        bar.setMaxWidth(Double.MAX_VALUE);
        follow(progress.done(), done -> bar.setProgress(done == null || done < 0 || done.isNaN()
                ? ProgressBar.INDETERMINATE_PROGRESS : Math.min(done, 1)));
        return bar;
    }

    private Node link(Link link) {
        Hyperlink hyperlink = styled(new Hyperlink(link.text()), "link");
        hyperlink.setOnAction(event -> {
            hyperlink.setVisited(false);
            askToOpen(link.address());
        });
        return hyperlink;
    }

    /** Asks the user whether to open {@code address} of the plugin in the browser, and opens it if so. */
    private void askToOpen(URI address) {
        boolean open = Question.of(window.stage(), Messages.get(MessageKey.PLUGIN_LINK_HEADER),
                        Messages.get(MessageKey.PLUGIN_LINK_TEXT, plugin.info().name(), address))
                .yes(Messages.get(MessageKey.PLUGIN_LINK_OPEN))
                .ask();
        if (open) {
            window.showAddress(address);
        }
    }

    // ---- Entering ----

    private Node button(Button button) {
        javafx.scene.control.Button node = styled(new javafx.scene.control.Button(button.text()), "button");
        button.icon().ifPresent(icon -> node.setGraphic(draw(icon)));
        button.onClick().ifPresent(onClick -> node.setOnAction(event -> onPluginThread(onClick)));
        button.action().ifPresent(action -> forAction(node, action));
        return node;
    }

    /**
     * Lets {@code node} run {@code action} for the script in front, and greys it out while the action cannot be
     * used, or while the plugin has not registered it.
     */
    private void forAction(javafx.scene.control.Button node, Action action) {
        Object reason = new Object();
        Optional<WindowAction> found = plugin.extensions().action(
                "plugin." + plugin.info().id() + "." + action.id());
        if (found.isEmpty()) {
            disableBecause(node, reason, true);
            return;
        }
        WindowAction windowAction = found.get();
        node.setOnAction(event -> windowAction.run(ActionTarget.inFront(window)));
        windowAction.enabled(ActionTarget.inFront(window)).ifPresent(enabled -> {
            disableBecause(node, reason, !Boolean.TRUE.equals(enabled.getValue()));
            listen(enabled, (observable, was, now) -> disableBecause(node, reason, !Boolean.TRUE.equals(now)));
        });
    }

    private Node toggle(Toggle toggle) {
        ToggleButton button = styled(new ToggleButton(toggle.text()), "toggle");
        follow(toggle.on(), on -> button.setSelected(Boolean.TRUE.equals(on)));
        button.setOnAction(event -> scope.set(toggle.on(), button.isSelected()));
        return button;
    }

    private Node checkbox(Checkbox checkbox) {
        CheckBox box = styled(new CheckBox(checkbox.text()), "checkbox");
        box.setWrapText(true);
        follow(checkbox.on(), on -> box.setSelected(Boolean.TRUE.equals(on)));
        box.setOnAction(event -> scope.set(checkbox.on(), box.isSelected()));
        return box;
    }

    private Node textField(TextField field) {
        javafx.scene.control.TextField node = styled(new javafx.scene.control.TextField(), "text-field");
        field.prompt().ifPresent(node::setPromptText);
        connect(node, field.text());
        return node;
    }

    private Node textArea(TextArea area) {
        javafx.scene.control.TextArea node = styled(new javafx.scene.control.TextArea(), "text-area");
        node.setWrapText(true);
        node.setPrefRowCount(4);
        area.prompt().ifPresent(node::setPromptText);
        connect(node, area.text());
        return node;
    }

    /** Shows {@code text} in {@code field} and writes every change into it. */
    private void connect(javafx.scene.control.TextInputControl field, Variable<String> text) {
        follow(text, shown -> {
            String value = Objects.toString(shown, "");
            if (!value.equals(field.getText())) { // only from elsewhere: setting it would move the caret
                field.setText(value);
            }
        });
        field.textProperty().addListener((observable, old, typed) -> scope.set(text, typed));
    }

    private Node numberField(NumberField field) {
        Spinner<Integer> spinner = styled(new Spinner<>(field.min(), field.max(), field.min()), "number-field");
        spinner.setEditable(true);
        SpinnerValueFactory<Integer> values = spinner.getValueFactory();
        follow(field.number(), number -> values.setValue(number == null ? field.min()
                : Math.clamp(number, field.min(), field.max())));
        values.valueProperty().addListener((observable, old, number) -> {
            if (number != null) {
                scope.set(field.number(), number);
            }
        });
        return spinner;
    }

    private Node slider(Slider slider) {
        javafx.scene.control.Slider node = styled(
                new javafx.scene.control.Slider(slider.min(), slider.max(), slider.min()), "slider");
        follow(slider.value(), value -> node.setValue(value == null ? slider.min()
                : Math.clamp(value, slider.min(), slider.max())));
        node.valueProperty().addListener((observable, old, value) -> scope.set(slider.value(), value.doubleValue()));
        return node;
    }

    private Node choiceField(ChoiceField field) {
        ComboBox<Choice> box = styled(new ComboBox<>(), "choice-field");
        box.setConverter(new StringConverter<>() {
            @Override
            public String toString(Choice choice) {
                return choice == null ? "" : choice.text();
            }

            @Override
            public Choice fromString(String text) {
                return box.getItems().stream().filter(choice -> choice.text().equals(text)).findFirst().orElse(null);
            }
        });
        // The value as this scope has it: on a settings tab or in a dialog that is the draft, not the setting
        // itself, so it is taken from what the field follows, never read from the variable.
        String[] chosenHere = {null};
        Runnable showChosen = () -> box.setValue(box.getItems().stream()
                .filter(choice -> choice.value().equals(chosenHere[0])).findFirst().orElse(null));
        follow(field.choices(), choices -> {
            box.getItems().setAll(choices == null ? List.of() : choices);
            showChosen.run();
        });
        follow(field.chosen(), chosen -> {
            chosenHere[0] = chosen;
            showChosen.run();
        });
        box.setOnAction(event -> { // also when the value is set above: then it is the same, and nothing is written
            Choice chosen = box.getValue();
            if (chosen != null && !chosen.value().equals(chosenHere[0])) {
                chosenHere[0] = chosen.value();
                scope.set(field.chosen(), chosen.value());
            }
        });
        return box;
    }

    private Node fileField(FileField field) {
        javafx.scene.control.TextField path = new javafx.scene.control.TextField();
        connect(path, field.path());
        return pathField("file-field", path, () -> {
            FileChooser chooser = new FileChooser();
            field.filterName().ifPresent(name -> chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(
                    name, field.extensions().stream().map(extension -> "*." + extension).toList())));
            startIn(path.getText()).ifPresent(chooser::setInitialDirectory); // the field shows the draft, if any
            return chooser.showOpenDialog(window.stage());
        }, field.path());
    }

    private Node folderField(FolderField field) {
        javafx.scene.control.TextField path = new javafx.scene.control.TextField();
        connect(path, field.path());
        return pathField("folder-field", path, () -> {
            DirectoryChooser chooser = new DirectoryChooser();
            startIn(path.getText()).ifPresent(chooser::setInitialDirectory); // the field shows the draft, if any
            return chooser.showDialog(window.stage());
        }, field.path());
    }

    /** A field for a path and a button that chooses one. */
    private Node pathField(String style, javafx.scene.control.TextField path,
                                  java.util.function.Supplier<File> choose, Variable<String> variable) {
        javafx.scene.control.Button button = new javafx.scene.control.Button(Messages.get(MessageKey.PLUGIN_CHOOSE));
        button.setOnAction(event -> {
            File chosen = choose.get();
            if (chosen != null) {
                scope.set(variable, chosen.getPath());
            }
        });
        HBox.setHgrow(path, Priority.ALWAYS);
        HBox box = styled(new HBox(path, button), style);
        box.getStyleClass().add(gap(Gap.SMALL));
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    /** The folder a chooser starts in: the one of {@code path}, if there is one. */
    private static Optional<File> startIn(String path) {
        if (path == null || path.isBlank()) {
            return Optional.empty();
        }
        File file = new File(path);
        File folder = file.isDirectory() ? file : file.getParentFile();
        return Optional.ofNullable(folder).filter(File::isDirectory);
    }

    /**
     * A field for a secret: what is typed is not shown; empty, the secret stays as it is. It is kept when the field
     * is left or Enter is pressed, or, in a settings tab or a dialog, with OK.
     */
    private Node secretField(SecretField field) {
        PasswordField node = styled(new PasswordField(), "secret-field");
        Runnable showKept = () -> node.setPromptText(Messages.get(plugin.secrets().get(field.key()).isPresent()
                ? MessageKey.PLUGIN_SECRET_KEPT : MessageKey.PLUGIN_SECRET_NONE));
        showKept.run();
        if (commits != null) {
            commits.add(() -> {
                if (!node.getText().isEmpty()) {
                    plugin.secrets().set(field.key(), node.getText());
                }
            });
        } else {
            Runnable keep = () -> {
                if (!node.getText().isEmpty()) {
                    plugin.secrets().set(field.key(), node.getText());
                    node.clear();
                    showKept.run();
                }
            };
            node.setOnAction(event -> keep.run());
            node.focusedProperty().addListener((observable, was, focused) -> {
                if (!focused) {
                    keep.run();
                }
            });
        }
        return node;
    }

    /**
     * A form: labels in a column at the left, fields at the right, which take the width that is left. A field that
     * is hidden or greyed out takes its label with it.
     */
    private Node form(Form form) {
        GridPane grid = styled(new GridPane(), "form");
        grid.getStyleClass().add(gap(Gap.MEDIUM));
        ColumnConstraints labels = new ColumnConstraints();
        ColumnConstraints fields = new ColumnConstraints();
        fields.setHgrow(Priority.ALWAYS);
        fields.setFillWidth(true);
        grid.getColumnConstraints().setAll(labels, fields);
        int row = 0;
        for (Form.FormRow formRow : form.rows()) {
            switch (formRow) {
                case Form.Heading heading -> {
                    Label label = styled(new Label(heading.text()), "text-heading");
                    grid.add(label, 0, row, 2, 1);
                }
                case Form.Explanation explanation -> {
                    Label label = styled(new Label(explanation.text()), "text-dimmed");
                    label.setWrapText(true);
                    label.setMinHeight(Region.USE_PREF_SIZE);
                    grid.add(label, 0, row, 2, 1);
                }
                case Form.Field field -> {
                    Node node = node(field.field());
                    if (node instanceof Region region && !(node instanceof javafx.scene.control.ButtonBase)) {
                        region.setMaxWidth(Double.MAX_VALUE);
                    }
                    if (field.label().isPresent()) {
                        Label label = styled(new Label(field.label().get()), "form-label");
                        label.visibleProperty().bind(node.visibleProperty());
                        label.managedProperty().bind(node.managedProperty());
                        label.disableProperty().bind(node.disableProperty());
                        grid.add(label, 0, row);
                        grid.add(node, 1, row);
                    } else {
                        grid.add(node, 0, row, 2, 1);
                    }
                }
            }
            row++;
        }
        return grid;
    }

    // ---- Lists and tables ----

    private Node itemList(ItemList list) {
        DetailsList<Item> details = new DetailsList<>("plugin-item-list",
                list.placeholder().orElse(Messages.get(MessageKey.PLUGIN_LIST_EMPTY)),
                () -> new ItemEntry(list.itemActions()), this::choose,
                (item, query) -> DetailsList.contains(item.text(), query)
                        || DetailsList.contains(item.detail().orElse(null), query));
        details.identifiedBy(item -> item.text() + "\n" + item.detail().orElse(""));
        follow(list.items(), items -> details.show(items == null ? List.of() : items));
        return details.node();
    }

    /** Goes to the line of {@code item} in the script in front, or calls its code. */
    private void choose(Item item) {
        item.line().ifPresent(line -> window.selected().ifPresent(script -> script.goTo(line, 0)));
        item.onSelect().ifPresent(this::onPluginThread);
    }

    /** One entry of an {@link ItemList}: a dot or symbol, the text, the detail below it; and its context menu. */
    private final class ItemEntry implements DetailsList.Entry<Item> {

        private final Label text = styled(new Label(), "item-text");
        private final Label detail = styled(new Label(), "item-detail");
        private final StackPane mark = styled(new StackPane(), "item-mark");
        private final HBox node;
        private Item shown;

        ItemEntry(List<Action> actions) {
            VBox lines = new VBox(text, detail);
            node = styled(new HBox(mark, lines), "item");
            node.getStyleClass().add(gap(Gap.SMALL));
            node.setAlignment(Pos.CENTER_LEFT);
            if (!actions.isEmpty()) {
                ContextMenu menu = new ContextMenu();
                node.setOnContextMenuRequested(event -> {
                    Item item = shown;
                    if (item == null) {
                        return;
                    }
                    menu.getItems().setAll(actions.stream().map(action -> menuItem(action, item)).toList());
                    menu.show(node, event.getScreenX(), event.getScreenY());
                    event.consume();
                });
            }
        }

        @Override
        public Node node() {
            return node;
        }

        @Override
        public void show(Item item, int index) {
            shown = item;
            text.setText(item.text());
            detail.setText(item.detail().orElse(""));
            detail.setVisible(item.detail().isPresent());
            detail.setManaged(item.detail().isPresent());
            Optional<Node> markNode = item.icon().map(ComponentNodes::draw)
                    .or(() -> item.color().map(color -> {
                        Circle circle = styled(new Circle(5), "dot");
                        fill(circle, color);
                        return circle;
                    }));
            mark.getChildren().setAll(markNode.stream().toList());
            mark.setVisible(markNode.isPresent());
            mark.setManaged(markNode.isPresent());
        }

        /** An entry of the context menu that runs {@code action} for {@code item} on the plugin's thread. */
        private MenuItem menuItem(Action action, Item item) {
            MenuItem menuItem = new MenuItem(action.name());
            action.icon().ifPresent(icon -> menuItem.setGraphic(draw(icon)));
            menuItem.setOnAction(event -> {
                ActionContext context = new WithItem(plugin.sources().contextNow(window.selected()), item);
                onPluginThread(() -> {
                    if (action.enabledWhen().test(context)) {
                        action.onRun().ifPresent(run -> run.accept(context));
                    }
                });
            });
            return menuItem;
        }
    }

    /** What an action of an entry's context menu runs for: the script in front, and the entry. */
    private record WithItem(ActionContext script, Item entry) implements ActionContext {

        @Override
        public boolean hasScript() {
            return script.hasScript();
        }

        @Override
        public Optional<ParserResult> parsedScript() {
            return script.parsedScript();
        }

        @Override
        public Optional<Item> item() {
            return Optional.of(entry);
        }
    }

    private <T> Node table(Table<T> table) {
        TableView<Table.Row<T>> view = styled(new TableView<>(), "table");
        view.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        view.setPlaceholder(new Label(Messages.get(MessageKey.PLUGIN_LIST_EMPTY)));
        List<String> headings = table.headings();
        for (int i = 0; i < headings.size(); i++) {
            int index = i;
            TableColumn<Table.Row<T>, String> column = new TableColumn<>(headings.get(i));
            column.setCellValueFactory(cell -> new ReadOnlyStringWrapper(
                    Objects.toString(cell.getValue().cells().get(index), "")));
            column.setComparator(NUMBERS_AS_NUMBERS);
            view.getColumns().add(column);
        }
        follow(table.rows(), rows -> {
            Table.Row<T> selected = view.getSelectionModel().getSelectedItem();
            view.getItems().setAll(rows == null ? List.of() : rows);
            view.sort();
            if (selected != null) { // the same thing stays selected, if it is still there
                view.getItems().stream().filter(row -> Objects.equals(row.item(), selected.item())).findFirst()
                        .ifPresent(row -> view.getSelectionModel().select(row));
            }
        });
        table.onSelect().ifPresent(onSelect -> view.getSelectionModel().selectedItemProperty().addListener(
                (observable, old, row) -> {
                    if (row != null && (old == null || !Objects.equals(old.item(), row.item()))) {
                        T item = row.item();
                        onPluginThread(() -> onSelect.accept(item));
                    }
                }));
        return view;
    }

    /** Sorts texts that are both numbers by their value, other texts as text, case ignored. */
    private static final Comparator<String> NUMBERS_AS_NUMBERS = (first, second) -> {
        Optional<BigDecimal> a = number(first);
        Optional<BigDecimal> b = number(second);
        if (a.isPresent() && b.isPresent()) {
            return a.get().compareTo(b.get());
        }
        return String.CASE_INSENSITIVE_ORDER.compare(first, second);
    };

    private static Optional<BigDecimal> number(String text) {
        try {
            return Optional.of(new BigDecimal(text.strip().replace(',', '.')));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    // ---- Changing structure ----

    /** Builds the content anew with a fresh instance whenever it changes; the old one is disposed. */
    private Node canvas(Canvas canvas) {
        CanvasNode node = styled(new CanvasNode(plugin.thread(), canvas.onMouse(), canvas.onKey()), "canvas");
        follow(canvas.drawing(), node::show);
        return node;
    }

    /**
     * A web page of the plugin; in its place a note if the plugin may not show web pages, or pages from the net.
     */
    private Node web(Web web) {
        Set<String> granted = plugin.granted();
        if (!granted.contains(Permissions.WEB)) {
            return note(Messages.get(MessageKey.PLUGIN_WEB_NOT_ALLOWED, plugin.info().name()));
        }
        boolean network = granted.contains(Permissions.NETWORK);
        if (web.kind() == Web.Kind.URL && !network) {
            return note(Messages.get(MessageKey.PLUGIN_WEB_NO_NETWORK, plugin.info().name()));
        }
        PluginPages.serve(plugin.info().id(), plugin::file, network);
        WebNode node = styled(new WebNode(plugin.info().id(), plugin.info().name(), place, web, plugin.thread(),
                this::askToOpen), "web");
        scope.closeWith(() -> javafx.application.Platform.runLater(node::close));
        return node;
    }

    /** A slot of the plugin with its own JavaFX content. */
    @SuppressWarnings("unchecked")
    private Node slot(Slotted slotted) {
        PluginSlot slot = styled(new PluginSlot(plugin.info().id(), plugin.info().name(), plugin::failed, place,
                (value, show) -> follow((Value<Object>) value, show)), "slot");
        scope.closeWith(() -> javafx.application.Platform.runLater(slot::dispose));
        slot.build((java.util.function.Consumer<FxSlot>) slotted.build());
        return slot;
    }

    /** A note in the place of a part the plugin may not show. */
    private Node note(String text) {
        Label label = styled(new Label(text), "text");
        label.getStyleClass().add(STYLE_PREFIX + "text-warning");
        label.setWrapText(true);
        label.setMinHeight(Region.USE_PREF_SIZE);
        return label;
    }

    private Node dynamic(Dynamic dynamic) {
        StackPane holder = styled(new StackPane(), "dynamic");
        holder.setAlignment(Pos.TOP_LEFT);
        ComponentNodes[] current = {null};
        follow(dynamic.content(), content -> {
            if (current[0] != null) {
                current[0].dispose();
            }
            if (content == null) {
                current[0] = null;
                holder.getChildren().clear();
                return;
            }
            current[0] = new ComponentNodes(plugin, window, scope.part(), commits).in(place);
            holder.getChildren().setAll(current[0].build(content));
        });
        return holder;
    }
}
