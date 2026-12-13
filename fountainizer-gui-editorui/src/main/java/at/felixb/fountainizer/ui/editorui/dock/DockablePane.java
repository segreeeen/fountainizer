package at.felixb.fountainizer.ui.editorui.dock;

import at.felixb.fountainizer.ui.editorui.common.Icon;
import at.felixb.fountainizer.ui.editorui.common.MessageKey;
import at.felixb.fountainizer.ui.editorui.common.Messages;
import at.felixb.fountainizer.ui.editorui.dock.DockArea;
import at.felixb.fountainizer.ui.editorui.dock.DockLayout;
import javafx.beans.property.StringProperty;
import javafx.beans.value.ObservableValue;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.RadioMenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.HeaderBar;
import javafx.scene.layout.HeaderDragType;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.IntPredicate;
import java.util.stream.Stream;

/**
 * A pane that can be docked at a side of the editor or float in a window of its own, with its header:
 * its title, what the pane adds itself (the preview: HTML or PDF), a list to choose the side it is docked at, a
 * button to let it float or dock it again, and one to hide it; symbols ({@link Icon}) with tooltips. The
 * header is also where it is grabbed to drag it ({@link DockArea}).
 * <p>
 * A pane with views has a bar with their tabs at its outer edge ({@link #withTabs}); collapsed, only
 * the bar is shown.
 */
public final class DockablePane {

    private static final String STYLE_CLASS = "dock-pane";

    private final String id;
    private final Label title;
    /** The bar of the tabs, if any, around the header and the content. */
    private final BorderPane node = new BorderPane();
    private final BorderPane body;
    private final HBox header;
    /** Floating, the title bar of its window: its title and the system's buttons, at the very top. */
    private final HeaderBar windowHeader = new HeaderBar();
    private final Label windowTitle = new Label();
    /** Floating, the top of the pane: the title bar of the window and below it the tabs, if any. */
    private final VBox floatingTop = new VBox(windowHeader);
    /** Makes the bar of the tabs for where the pane is; null for a pane without tabs. */
    private Function<DockLayout.Placement, Node> tabs;
    private final MenuButton sideChoice = new MenuButton();
    private final Map<DockLayout.Side, RadioMenuItem> sideItems = new EnumMap<>(DockLayout.Side.class);
    /** In the list of sides: one place back (up or left) or on (down or right) among the panes at the side. */
    private final SeparatorMenuItem moveSeparator = new SeparatorMenuItem();
    private final MenuItem moveBack = new MenuItem();
    private final MenuItem moveOn = new MenuItem();
    private final Button floatButton = new Button();
    private final Button hideButton = new Button(null, Icon.CROSS.node());
    /** The sides the pane may be docked at. */
    private Set<DockLayout.Side> sides = EnumSet.allOf(DockLayout.Side.class);
    /** Runs when the pane is taken away for good ({@link DockArea#remove}). */
    private Runnable onRemoved = () -> { };

    /**
     * @param id      as in {@link DockLayout#PANES}
     * @param title   shown in the header and as the title of its own window
     * @param content what the pane shows
     * @param extras  more controls for the header, after the title
     */
    public DockablePane(String id, String title, Node content, List<Node> extras) {
        this.id = id;
        this.title = new Label(title);
        this.title.getStyleClass().add("dock-title");

        ToggleGroup sides = new ToggleGroup();
        Stream.of(DockLayout.Side.values()).forEach(side -> {
            RadioMenuItem item = new RadioMenuItem(Messages.get(side.messageKey()), Icon.docked(side).node());
            item.setToggleGroup(sides);
            sideItems.put(side, item);
            sideChoice.getItems().add(item);
        });
        sideChoice.getItems().addAll(moveSeparator, moveBack, moveOn);
        sideChoice.setFocusTraversable(false);
        floatButton.setFocusTraversable(false);
        hideButton.setFocusTraversable(false);
        hideButton.setTooltip(new Tooltip(Messages.get(MessageKey.DOCK_HIDE_TIP)));

        Region space = new Region();
        HBox.setHgrow(space, Priority.ALWAYS);
        header = new HBox(this.title);
        header.getChildren().addAll(extras);
        header.getChildren().addAll(space, sideChoice, floatButton, hideButton);
        header.setAlignment(Pos.CENTER_LEFT);
        header.getStyleClass().add("dock-header");
        header.setMaxWidth(Double.MAX_VALUE);
        HeaderBar.setAlignment(header, Pos.CENTER_LEFT);
        windowTitle.getStyleClass().add("window-title");
        HeaderBar.setDragType(windowTitle, HeaderDragType.DRAGGABLE_SUBTREE); // with its text, under the mouse
        windowHeader.setCenter(windowTitle);
        windowHeader.getStyleClass().add("window-header");

        body = new BorderPane(content, header, null, null, null);
        node.setCenter(body);
        node.getStyleClass().add(STYLE_CLASS);
    }

    /** Floating, the title of the window, shown in its title bar. */
    void showWindowTitle(ObservableValue<String> title) {
        windowTitle.textProperty().bind(title);
    }

    /** Gives the pane a bar of tabs, made by {@code tabs} for where the pane is. */
    public DockablePane withTabs(Function<DockLayout.Placement, Node> tabs) {
        this.tabs = tabs;
        return this;
    }

    /**
     * Lets the pane be docked only at {@code allowed}, at least one side; the list of sides shows only those. All
     * sides if this is not called. Call it before the pane is added to its {@link DockArea}.
     */
    public DockablePane withSides(Set<DockLayout.Side> allowed) {
        if (allowed.isEmpty()) {
            throw new IllegalArgumentException("A pane needs at least one side to be docked at");
        }
        sides = EnumSet.copyOf(allowed);
        sideItems.forEach((side, item) -> item.setVisible(sides.contains(side)));
        return this;
    }

    /** The sides the pane may be docked at. */
    Set<DockLayout.Side> sides() {
        return sides;
    }

    public void setTitle(String text) {
        title.setText(text);
    }

    /**
     * Runs {@code onRemoved} when the pane is taken away for good, such as the pane of a plugin that stops; not when
     * it is hidden or moved.
     */
    public void onRemoved(Runnable onRemoved) {
        this.onRemoved = Objects.requireNonNull(onRemoved);
    }

    /** The pane is taken away for good. */
    void removed() {
        onRemoved.run();
    }

    public String id() {
        return id;
    }

    StringProperty titleProperty() {
        return title.textProperty();
    }

    Node node() {
        return node;
    }

    /** Where the pane is grabbed to drag it. */
    Node header() {
        return header;
    }

    /**
     * What the header does: {@code dockAt} with the side chosen in the list, {@code move} with -1 or 1 for the
     * entries that move it one place back or on at its side, which are enabled when {@code canMove} says so as the
     * list opens, {@code toggleFloating} for the button that lets it float or docks it again, {@code hide} for the
     * one that hides it.
     */
    void onActions(Consumer<DockLayout.Side> dockAt, IntConsumer move, IntPredicate canMove, Runnable toggleFloating,
                   Runnable hide) {
        sideItems.forEach((side, item) -> item.setOnAction(event -> dockAt.accept(side)));
        moveBack.setOnAction(event -> move.accept(-1));
        moveOn.setOnAction(event -> move.accept(1));
        sideChoice.setOnShowing(event -> {
            moveBack.setDisable(!canMove.test(-1));
            moveOn.setDisable(!canMove.test(1));
        });
        floatButton.setOnAction(event -> toggleFloating.run());
        hideButton.setOnAction(event -> hide.run());
    }

    /**
     * Shows where the pane is: the list shows the side (or that it floats), the button what it does: let it float,
     * or dock it at the side it goes back to. The bar of the tabs is at the outer edge: left or right at those
     * sides, else at the top; collapsed, the pane is only the bar.
     */
    void show(DockLayout.Placement placement) {
        boolean floating = placement.floating();
        // floating, the window's own close button does it: it docks the pane again
        hideButton.setVisible(!floating);
        hideButton.setManaged(!floating);
        // floating, the title bar of the window is at the very top of the window, above the tabs too: only there does
        // the window move with it and keep the system's buttons at its corner
        Node bar = tabs == null ? null : tabs.apply(placement);
        boolean vertical = !floating && !placement.side().horizontal();
        Node top = vertical ? null : bar;
        if (floating) {
            floatingTop.getChildren().setAll(windowHeader);
            if (top != null) {
                floatingTop.getChildren().add(top);
            }
            top = floatingTop;
        }
        node.setTop(top);
        if (tabs != null) {
            node.setLeft(vertical && placement.side() == DockLayout.Side.LEFT ? bar : null);
            node.setRight(vertical && placement.side() == DockLayout.Side.RIGHT ? bar : null);
            node.setCenter(placement.collapsedDocked() ? null : body);
        }
        sideItems.forEach((side, item) -> item.setSelected(!placement.floating() && side == placement.side()));
        // up and down at the left and the right, where the panes are stacked; left and right at the top and the bottom
        boolean across = placement.side().horizontal();
        moveBack.setText(Messages.get(across ? MessageKey.DOCK_MOVE_LEFT : MessageKey.DOCK_MOVE_UP));
        moveOn.setText(Messages.get(across ? MessageKey.DOCK_MOVE_RIGHT : MessageKey.DOCK_MOVE_DOWN));
        moveSeparator.setVisible(!floating);
        moveBack.setVisible(!floating);
        moveOn.setVisible(!floating);
        sideChoice.setGraphic((placement.floating() ? Icon.FLOATING : Icon.docked(placement.side())).node());
        MessageKey where = placement.floating() ? MessageKey.DOCK_FLOATING : placement.side().messageKey();
        sideChoice.setTooltip(new Tooltip(Messages.get(MessageKey.DOCK_SIDE_TIP) + ": " + Messages.get(where)));
        floatButton.setGraphic((placement.floating() ? Icon.docked(placement.side()) : Icon.FLOATING).node());
        floatButton.setTooltip(new Tooltip(
                Messages.get(placement.floating() ? MessageKey.DOCK_DOCK_TIP : MessageKey.DOCK_FLOAT_TIP)));
    }
}
