package at.hsol.fountainizer.ui.editorui.dock;

import at.hsol.fountainizer.ui.editorui.common.DragStart;
import at.hsol.fountainizer.ui.editorui.common.MessageKey;
import at.hsol.fountainizer.ui.editorui.common.Messages;
import at.hsol.fountainizer.ui.editorui.details.ScriptDetailsPane;
import at.hsol.fountainizer.ui.editorui.dock.DockBars;
import at.hsol.fountainizer.ui.editorui.dock.DockLayout;
import at.hsol.fountainizer.ui.editorui.dock.DockablePane;
import at.hsol.fountainizer.ui.editorui.theme.Theme;
import javafx.beans.binding.Bindings;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.geometry.Bounds;
import javafx.geometry.Orientation;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.SplitPane;
import javafx.scene.input.DataFormat;
import javafx.scene.input.DragEvent;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.StageStyle;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.UnaryOperator;

/**
 * The editor of a window with the panes around it (spec, 4.18), laid out as its {@link DockLayout} says. Top and
 * bottom go over the whole width, left, editor and right lie between them; the borders between them can be moved.
 * A pane is moved with the list and the buttons in its header ({@link DockablePane}), or dragged by its header:
 * dropped near a side of the window, it is docked there (a marker shows where); dropped outside the window, it gets
 * a window of its own there. Closing that window docks it again.
 * <p>
 * A collapsed pane (spec, 4.20) is only the bar of its tabs, at the edge of its side, outside the borders that can be
 * moved; its side keeps its size for when it is opened again.
 */
public final class DockArea {

    /** Marks a drag as one of a pane; other drops (tabs, text, files) are left alone. */
    private static final DataFormat PANE = new DataFormat("application/x-fountainizer-pane");
    private static final String DROP_MARKER_STYLE_CLASS = "dock-drop-marker";
    /** A pane that floats for the first time: this big, beside the window. */
    private static final double FLOATING_WIDTH = 600;
    private static final double FLOATING_HEIGHT = 800;
    private static final double FLOATING_OFFSET = 40;
    /** How much of the window a side takes until its border is moved: half the width, a third of the height. */
    private static final double SIDE_SHARE = 0.5;
    private static final double TOP_BOTTOM_SHARE = 0.3;
    /** The script details (spec, 4.20) are lists: alone at a side, this wide until the border is moved. */
    private static final double DETAILS_WIDTH = 280;
    /** For the share of the script details while the window has no width yet. */
    private static final double ASSUMED_WIDTH = 1400;

    /** The pane being dragged and the area it belongs to; there is only one drag at a time. */
    private static DockablePane dragged;
    private static DockArea draggedFrom;

    private final Stage owner;
    private final Node center;
    private final Map<String, DockablePane> panes = new LinkedHashMap<>();
    private final Map<String, Stage> floatingWindows = new HashMap<>();
    private final Map<String, BooleanProperty> shown = new HashMap<>();
    private final StackPane root = new StackPane();
    private final Region dropMarker = new Region();
    /** The split panes of the current layout; emptied before the next, so no node is in two of them. */
    private final List<SplitPane> splits = new ArrayList<>();
    /** The same for what holds the bars of collapsed panes. */
    private final List<BorderPane> edges = new ArrayList<>();
    private final List<Pane> bars = new ArrayList<>();
    private DockLayout layout = DockLayout.defaults();
    private final List<Runnable> usedListeners = new ArrayList<>();

    /**
     * @param owner  the window; floating panes belong to it
     * @param center the editor, which stays in the middle
     */
    public DockArea(Stage owner, Node center) {
        this.owner = owner;
        this.center = center;
        dropMarker.getStyleClass().add(DROP_MARKER_STYLE_CLASS);
        dropMarker.setManaged(false);
        dropMarker.setMouseTransparent(true);
        dropMarker.setVisible(false);
        root.getChildren().setAll(center, dropMarker);
        owner.showingProperty().addListener((observable, wasShowing, showing) -> {
            if (showing) {
                floatingWindows.values().forEach(Stage::show); // their owner must be showing first
            }
        });
        acceptDrops();
    }

    Node node() {
        return root;
    }

    /** Adds a pane, where the layout has it; a pane the layout does not know yet is where it is by default. */
    public void add(DockablePane pane) {
        String id = pane.id();
        panes.put(id, pane);
        layout = layout.knowing(List.of(id));
        pane.onActions(side -> dockAt(id, side, Integer.MAX_VALUE), () -> toggleFloating(id),
                () -> setShown(id, false));
        makeDraggable(pane);
        BooleanProperty paneShown = new SimpleBooleanProperty(layout.placement(id).shown());
        paneShown.addListener((observable, wasShown, isShown) -> setShown(id, isShown));
        shown.put(id, paneShown);
        rebuild();
    }

    /**
     * Takes a pane away, such as the pane of a plugin that is gone. The layout keeps its place, for when it comes
     * again.
     */
    public void remove(String id) {
        DockablePane pane = panes.remove(id);
        if (pane == null) {
            return;
        }
        shown.remove(id);
        if (floatingWindows.containsKey(id)) {
            closeFloatingWindow(id);
        }
        rebuild();
        pane.removed();
    }

    /** Whether the pane is shown; set it to show or hide the pane (the View menu). */
    public BooleanProperty shownProperty(String id) {
        return shown.get(id);
    }

    /** The layout as it is now, with the borders and floating windows where the user put them. */
    public DockLayout layout() {
        DockLayout current = layout;
        for (Map.Entry<String, Stage> floating : floatingWindows.entrySet()) { // each step builds on the last
            Stage stage = floating.getValue();
            if (stage.getWidth() > 0 && stage.getHeight() > 0) {
                current = current.floatingAt(floating.getKey(), new DockLayout.Bounds(stage.getX(), stage.getY(),
                        stage.getWidth(), stage.getHeight()));
            }
        }
        return current;
    }

    /** Puts {@code newLayout} to use; panes it does not know are where they are by default. */
    public void use(DockLayout newLayout) {
        layout = newLayout.knowing(panes.keySet());
        rebuild();
        usedListeners.forEach(Runnable::run);
    }

    /** {@code listener} runs after another layout was put to use, e.g. for the bars around ({@link DockBars}). */
    void onUse(Runnable listener) {
        usedListeners.add(listener);
    }

    /** Changes the layout, e.g. what a pane with views shows ({@link ScriptDetailsPane}). */
    public void change(UnaryOperator<DockLayout> change) {
        use(change.apply(layout()));
    }

    /** Changes something the layout keeps that does not change where the panes are, such as an order of a view. */
    public void keep(UnaryOperator<DockLayout> change) {
        layout = change.apply(layout);
    }

    /** The current placement of a pane. */
    public DockLayout.Placement placement(String id) {
        return layout.placement(id);
    }

    /** Docks the pane at {@code side}, at {@code index} among the panes there (at the end if too big). */
    void dockAt(String id, DockLayout.Side side, int index) {
        use(layout().dockedAt(id, side, index));
    }

    /**
     * Lets a docked pane float in a window of its own, or docks a floating one again where it was. The first time it
     * floats, its window is where the pane was.
     */
    void toggleFloating(String id) {
        DockLayout current = layout();
        if (current.placement(id).floating()) {
            use(current.dockedBack(id));
        } else {
            use(current.floating(id, current.placement(id).bounds() != null ? null : onScreen(id)));
        }
    }

    /** Where the pane is on the screen now; null if it is not shown. */
    private DockLayout.Bounds onScreen(String id) {
        Node node = panes.get(id).node();
        Bounds bounds = node.getScene() == null ? null : node.localToScreen(node.getLayoutBounds());
        return bounds == null || bounds.getWidth() <= 0 ? null
                : new DockLayout.Bounds(bounds.getMinX(), bounds.getMinY(), bounds.getWidth(), bounds.getHeight());
    }

    void setShown(String id, boolean isShown) {
        if (layout.placement(id).shown() != isShown) {
            use(layout().shown(id, isShown));
        }
    }

    /** A window of its own for the pane, at that place on the screen; one that floats already just moves there. */
    private void floatAt(String id, double screenX, double screenY) {
        Stage stage = floatingWindows.get(id);
        if (stage != null) {
            stage.setX(screenX);
            stage.setY(screenY);
            return;
        }
        Node node = panes.get(id).node();
        Bounds size = node.getLayoutBounds();
        double width = size.getWidth() > 0 ? size.getWidth() : FLOATING_WIDTH;
        double height = size.getHeight() > 0 ? size.getHeight() : FLOATING_HEIGHT;
        use(layout().floating(id, new DockLayout.Bounds(screenX, screenY, width, height)));
    }

    // ---- Laying out ----

    private void rebuild() {
        splits.forEach(split -> split.getItems().clear());
        splits.clear();
        edges.forEach(edge -> edge.getChildren().clear());
        edges.clear();
        bars.forEach(bar -> bar.getChildren().clear());
        bars.clear();
        List.copyOf(floatingWindows.keySet()).stream() // a copy: closing a window takes it out of the map
                .filter(id -> !layout.placement(id).shown() || !layout.placement(id).floating())
                .forEach(this::closeFloatingWindow);

        Node middle = withEdges(split(center, DockLayout.Side.LEFT, DockLayout.Side.RIGHT),
                DockLayout.Side.LEFT, DockLayout.Side.RIGHT);
        Node all = withEdges(split(middle, DockLayout.Side.TOP, DockLayout.Side.BOTTOM),
                DockLayout.Side.TOP, DockLayout.Side.BOTTOM);
        root.getChildren().setAll(all, dropMarker);

        layout.floating().stream()
                .filter(id -> panes.containsKey(id) && !floatingWindows.containsKey(id))
                .forEach(this::openFloatingWindow);
        panes.forEach((id, pane) -> {
            pane.show(layout.placement(id));
            shown.get(id).set(layout.placement(id).shown());
        });
    }

    /** The open panes docked at a side, stacked; none if there are none. */
    private Optional<Node> side(DockLayout.Side side) {
        List<Node> nodes = docked(side, false);
        if (nodes.size() <= 1) {
            return nodes.stream().findFirst();
        }
        SplitPane stack = new SplitPane(nodes.toArray(Node[]::new));
        stack.setOrientation(side.horizontal() ? Orientation.HORIZONTAL : Orientation.VERTICAL);
        splits.add(stack);
        return Optional.of(stack);
    }

    /** The panes docked at a side that are collapsed, or those that are open. */
    private List<Node> docked(DockLayout.Side side, boolean collapsed) {
        return layout.docked(side).stream()
                .filter(id -> panes.containsKey(id) && layout.placement(id).collapsedDocked() == collapsed)
                .map(id -> panes.get(id).node())
                .toList();
    }

    /** {@code inner} with the bars of the collapsed panes of the two sides at its edges. */
    private Node withEdges(Node inner, DockLayout.Side first, DockLayout.Side last) {
        Optional<Node> firstBars = bars(first);
        Optional<Node> lastBars = bars(last);
        if (firstBars.isEmpty() && lastBars.isEmpty()) {
            return inner;
        }
        BorderPane edge = new BorderPane(inner);
        if (first.horizontal()) {
            firstBars.ifPresent(edge::setTop);
            lastBars.ifPresent(edge::setBottom);
        } else {
            firstBars.ifPresent(edge::setLeft);
            lastBars.ifPresent(edge::setRight);
        }
        edges.add(edge);
        return edge;
    }

    /** The bars of the collapsed panes of a side, side by side; none if there are none. */
    private Optional<Node> bars(DockLayout.Side side) {
        List<Node> nodes = docked(side, true);
        if (nodes.isEmpty()) {
            return Optional.empty();
        }
        Pane row = side.horizontal() ? new VBox() : new HBox();
        row.getChildren().setAll(nodes);
        bars.add(row);
        return Optional.of(row);
    }

    /**
     * The open panes of {@code firstSide}, {@code middle} and those of {@code lastSide} in a row; without panes at
     * the sides just the middle. The borders keep the sizes of the sides in the layout, and moving them changes those.
     */
    private Node split(Node middle, DockLayout.Side firstSide, DockLayout.Side lastSide) {
        Optional<Node> first = side(firstSide);
        Optional<Node> last = side(lastSide);
        if (first.isEmpty() && last.isEmpty()) {
            return middle;
        }
        SplitPane split = new SplitPane();
        split.setOrientation(firstSide.horizontal() ? Orientation.VERTICAL : Orientation.HORIZONTAL);
        first.ifPresent(split.getItems()::add);
        split.getItems().add(middle);
        last.ifPresent(split.getItems()::add);
        splits.add(split);
        int lastDivider = split.getItems().size() - 2;
        // all positions first, then the listeners: placing one divider may move the other
        first.ifPresent(node -> split.setDividerPosition(0, size(firstSide)));
        last.ifPresent(node -> split.setDividerPosition(lastDivider, 1 - size(lastSide)));
        first.ifPresent(node -> split.getDividers().getFirst().positionProperty().addListener(
                (observable, oldPosition, position) -> layout = layout.withSize(firstSide, position.doubleValue())));
        last.ifPresent(node -> split.getDividers().get(lastDivider).positionProperty().addListener(
                (observable, oldPosition, position) -> layout = layout.withSize(lastSide, 1 - position.doubleValue())));
        return split;
    }

    /**
     * How much of the window a side takes: as set by moving its border, else by default; the script details alone at
     * the left or right as wide as a list needs.
     */
    private double size(DockLayout.Side side) {
        return layout.size(side).orElseGet(() -> {
            if (side.horizontal()) {
                return TOP_BOTTOM_SHARE;
            }
            List<String> open = layout.docked(side).stream()
                    .filter(id -> !layout.placement(id).collapsedDocked()).toList();
            if (!open.equals(List.of(DockLayout.DETAILS))) {
                return SIDE_SHARE;
            }
            double width = root.getWidth() > 0 ? root.getWidth() : owner.getWidth() > 0 ? owner.getWidth()
                    : ASSUMED_WIDTH;
            return Math.clamp(DETAILS_WIDTH / width, 0.1, SIDE_SHARE);
        });
    }

    private void openFloatingWindow(String id) {
        DockablePane pane = panes.get(id);
        Stage stage = new Stage();
        stage.initOwner(owner);
        stage.initStyle(StageStyle.EXTENDED); // the pane's header is its title bar (DockablePane, spec 4.24)
        stage.titleProperty().bind(Bindings.createStringBinding(
                () -> Messages.get(MessageKey.DOCK_WINDOW_TITLE, pane.titleProperty().get(), owner.getTitle()),
                pane.titleProperty(), owner.titleProperty()));
        pane.showWindowTitle(stage.titleProperty());
        Theme.colorSystemButtons(stage);
        DockLayout.Bounds bounds = layout.placement(id).bounds();
        boolean onAScreen = bounds != null && !Screen.getScreensForRectangle(
                bounds.x(), bounds.y(), bounds.width(), bounds.height()).isEmpty();
        if (onAScreen) {
            stage.setX(bounds.x());
            stage.setY(bounds.y());
        } else {
            stage.setX(owner.getX() + Math.max(0, owner.getWidth() - FLOATING_WIDTH - FLOATING_OFFSET));
            stage.setY(owner.getY() + FLOATING_OFFSET); // over the right of the window
        }
        stage.setScene(new Scene((Parent) pane.node(),
                bounds != null ? bounds.width() : FLOATING_WIDTH, bounds != null ? bounds.height() : FLOATING_HEIGHT));
        stage.setOnCloseRequest(event -> {
            event.consume();
            use(layout().dockedBack(id)); // closing it docks the pane again
        });
        floatingWindows.put(id, stage);
        if (owner.isShowing()) {
            stage.show();
        }
    }

    private void closeFloatingWindow(String id) {
        Stage stage = floatingWindows.remove(id);
        layout = layout.floatingAt(id, new DockLayout.Bounds(stage.getX(), stage.getY(), stage.getWidth(),
                stage.getHeight())); // it floats there again next time
        stage.getScene().setRoot(new Region()); // the pane goes back into the window
        stage.hide();
    }

    // ---- Dragging ----

    private void makeDraggable(DockablePane pane) {
        Node handle = pane.header();
        handle.setOnDragDetected(event -> {
            DragStart.from(handle, PANE, pane.id());
            dragged = pane;
            draggedFrom = this;
            event.consume();
        });
        handle.setOnDragDone(event -> {
            if (dragged == pane && event.getTransferMode() == null) { // dropped outside the window
                floatAt(pane.id(), event.getScreenX(), event.getScreenY());
            }
            dragged = null;
            draggedFrom = null;
            event.consume();
        });
    }

    /** A pane of this window dropped onto it is docked at the side nearest to where it is dropped. */
    private void acceptDrops() {
        root.addEventFilter(DragEvent.DRAG_OVER, event -> {
            if (isOurs(event)) {
                event.acceptTransferModes(TransferMode.MOVE);
                showDropMarker(sideAt(event.getX(), event.getY()));
                event.consume();
            }
        });
        root.addEventFilter(DragEvent.DRAG_EXITED, event -> dropMarker.setVisible(false));
        root.addEventFilter(DragEvent.DRAG_DROPPED, event -> {
            dropMarker.setVisible(false);
            if (isOurs(event)) {
                DockLayout.Side side = sideAt(event.getX(), event.getY());
                dockAt(dragged.id(), side, dropIndex(side, event.getSceneX(), event.getSceneY()));
                event.setDropCompleted(true);
                event.consume();
            }
        });
    }

    private boolean isOurs(DragEvent event) {
        return dragged != null && draggedFrom == this && event.getDragboard().hasContent(PANE);
    }

    /** The side of the window nearest to the point, measured in parts of its width and height. */
    private DockLayout.Side sideAt(double x, double y) {
        return DockLayout.Side.nearest(x / root.getWidth(), y / root.getHeight());
    }

    /** Among the panes at {@code side}, where the dragged one lands: after those whose middle is before the point. */
    private int dropIndex(DockLayout.Side side, double sceneX, double sceneY) {
        return (int) layout.docked(side).stream()
                .filter(id -> !id.equals(dragged.id()) && panes.containsKey(id))
                .map(id -> panes.get(id).node())
                .map(node -> node.localToScene(node.getLayoutBounds()))
                .filter(bounds -> side.horizontal() ? bounds.getCenterX() < sceneX : bounds.getCenterY() < sceneY)
                .count();
    }

    /** Where the pane would be docked: a strip along that side, as wide as the side would be. */
    private void showDropMarker(DockLayout.Side side) {
        double width = root.getWidth();
        double height = root.getHeight();
        double size = size(side);
        Point2D topLeft = switch (side) {
            case LEFT, TOP -> new Point2D(0, 0);
            case RIGHT -> new Point2D(width * (1 - size), 0);
            case BOTTOM -> new Point2D(0, height * (1 - size));
        };
        dropMarker.resizeRelocate(topLeft.getX(), topLeft.getY(),
                side.horizontal() ? width : width * size, side.horizontal() ? height * size : height);
        dropMarker.setVisible(true);
    }
}
