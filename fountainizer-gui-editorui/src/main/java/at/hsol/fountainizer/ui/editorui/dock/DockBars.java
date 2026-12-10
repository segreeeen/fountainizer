package at.hsol.fountainizer.ui.editorui.dock;

import at.hsol.fountainizer.ui.editorui.common.MessageKey;
import at.hsol.fountainizer.ui.editorui.common.Messages;
import at.hsol.fountainizer.ui.editorui.common.Symbols;
import at.hsol.fountainizer.ui.editorui.dock.DockArea;
import at.hsol.fountainizer.ui.editorui.dock.DockLayout;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.geometry.Point2D;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.RadioMenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.StageStyle;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/**
 * The slim bars of a window (spec, 4.31, 4.32): the toolbar and the search bar, around the panes and the editor
 * ({@link DockArea}), at the outer edge of the window, or each in a small window of its own. A bar has a grip in
 * front: dragged to a side of the window, the bar is docked there; dragged out of the window, it floats there. A
 * click on its arrow, or the right mouse button on the grip, opens a menu: the sides, floating or docking again,
 * hiding. Floating, the grip moves its window. Where the bars are is kept in the {@link DockLayout} of the window.
 */
public final class DockBars {

    /** What a bar shows; it lies across or upright as its side says. */
    public interface Bar {

        public Node node();

        /** Upright at the left or right, else across. */
        void orient(boolean upright);
    }

    private static final String MARKER_STYLE_CLASS = "dock-drop-marker";
    /** How far from the window a floating bar first is, if it never floated. */
    private static final double FLOATING_OFFSET = 60;
    /** How far the mouse must move with the button held to drag a bar, not click it. */
    private static final double DRAG_DISTANCE = 4;
    /** The strip the marker shows for a bar: this thick. */
    private static final double MARKER_THICKNESS = 44;

    /** One bar: its content, where it may go, and what holds it with its grip. */
    private final class Entry {
        final String id;
        final Bar bar;
        final Set<DockLayout.Side> sides;
        final Label grip = new Label();
        final Label arrow = new Label(Symbols.MENU);
        final BooleanProperty shown = new SimpleBooleanProperty();
        Pane holder;
        Stage window;

        Entry(String id, Bar bar, Set<DockLayout.Side> sides) {
            this.id = id;
            this.bar = bar;
            this.sides = sides;
            grip.getStyleClass().add("dock-bar-grip");
            grip.setTooltip(new Tooltip(Messages.get(MessageKey.DOCKBAR_GRIP_TIP)));
            arrow.getStyleClass().add("dock-bar-arrow");
            arrow.setOnMouseClicked(event -> {
                if (event.getButton() == MouseButton.PRIMARY) {
                    menu(this).show(arrow, event.getScreenX(), event.getScreenY());
                }
                event.consume();
            });
            grip.setOnContextMenuRequested(event -> {
                menu(this).show(grip, event.getScreenX(), event.getScreenY());
                event.consume();
            });
            dragWithGrip(this);
            shown.addListener((observable, was, is) -> {
                if (placement(id).shown() != is) {
                    place(id, placement(id).shown(is));
                }
            });
        }
    }

    private final Stage owner;
    private final DockArea dock;
    private final BorderPane around = new BorderPane();
    private final Region marker = new Region();
    private final StackPane root = new StackPane(around, marker);
    private final Map<String, Entry> bars = new LinkedHashMap<>();
    /** While a docked bar is dragged by its grip: where the mouse was pressed, in the grip. */
    private final Map<String, Point2D> pressedAt = new HashMap<>();

    /**
     * @param owner the window
     * @param dock  the panes and the editor, in the middle
     */
    public DockBars(Stage owner, DockArea dock) {
        this.owner = owner;
        this.dock = dock;
        around.setCenter(dock.node());
        marker.getStyleClass().add(MARKER_STYLE_CLASS);
        marker.setManaged(false);
        marker.setMouseTransparent(true);
        marker.setVisible(false);
        dock.onUse(this::rebuild); // another layout, e.g. reset (spec, 4.18)
        owner.showingProperty().addListener((observable, was, showing) -> {
            if (showing) {
                bars.values().stream().filter(entry -> entry.window != null).forEach(entry -> entry.window.show());
            }
        });
    }

    public Node node() {
        return root;
    }

    /** Adds the bar {@code id}; it may be docked at {@code sides} and float. */
    public void add(String id, Bar bar, Set<DockLayout.Side> sides) {
        bars.put(id, new Entry(id, bar, EnumSet.copyOf(sides)));
        rebuild();
    }

    /** Whether the bar is shown; set it to show or hide it (the View menu, the search). */
    public BooleanProperty shownProperty(String id) {
        return bars.get(id).shown;
    }

    private DockLayout.BarPlacement placement(String id) {
        return dock.layout().bar(id);
    }

    private void place(String id, DockLayout.BarPlacement placement) {
        dock.keep(layout -> layout.withBar(id, placement));
        rebuild();
    }

    // ---- Laying out ----

    private void rebuild() {
        Map<DockLayout.Side, List<Node>> docked = new HashMap<>();
        for (Entry entry : bars.values()) { // a loop: it places each bar and collects them by side
            DockLayout.BarPlacement placement = placement(entry.id);
            DockLayout.Side side = entry.sides.contains(placement.side()) ? placement.side() : DockLayout.Side.TOP;
            boolean floating = placement.shown() && placement.floating();
            if (entry.window != null && !floating) {
                closeWindow(entry);
            }
            entry.shown.set(placement.shown());
            if (!placement.shown()) {
                continue;
            }
            boolean upright = !floating && !side.horizontal();
            entry.bar.orient(upright);
            entry.grip.setText(upright ? Symbols.GRIP_UPRIGHT_BAR : Symbols.GRIP_LYING_BAR);
            HBox handle = new HBox(entry.grip, entry.arrow);
            handle.setAlignment(Pos.CENTER);
            handle.getStyleClass().add("dock-bar-handle");
            Node content = entry.bar.node();
            if (upright) {
                VBox.setVgrow(content, Priority.ALWAYS);
                entry.holder = new VBox(handle, content);
            } else {
                HBox.setHgrow(content, Priority.ALWAYS);
                entry.holder = new HBox(handle, content);
                ((HBox) entry.holder).setAlignment(Pos.CENTER_LEFT);
            }
            entry.holder.getStyleClass().addAll("dock-bar", upright ? "upright" : "across");
            if (floating) {
                showWindow(entry);
            } else {
                docked.computeIfAbsent(side, s -> new ArrayList<>()).add(entry.holder);
            }
        }
        // the toolbar is the outermost: first at the top and left, last at the bottom and right
        // null clears a side of the BorderPane
        around.setTop(stack(docked.get(DockLayout.Side.TOP), false, false).orElse(null));
        around.setBottom(stack(docked.get(DockLayout.Side.BOTTOM), false, true).orElse(null));
        around.setLeft(stack(docked.get(DockLayout.Side.LEFT), true, false).orElse(null));
        around.setRight(stack(docked.get(DockLayout.Side.RIGHT), true, true).orElse(null));
    }

    /** The bars of a side, the first one outermost; none if there are none. */
    private static Optional<Node> stack(List<Node> holders, boolean sideBySide, boolean reversed) {
        if (holders == null || holders.isEmpty()) {
            return Optional.empty();
        }
        List<Node> ordered = new ArrayList<>(holders);
        if (reversed) {
            Collections.reverse(ordered);
        }
        Node[] nodes = ordered.toArray(Node[]::new);
        return Optional.of(sideBySide ? new HBox(nodes) : new VBox(nodes));
    }

    private void showWindow(Entry entry) {
        if (entry.window == null) {
            Stage window = new Stage();
            window.initOwner(owner);
            window.initStyle(StageStyle.UNDECORATED); // moved by its grip (spec, 4.31)
            window.setScene(new Scene(new StackPane()));
            DockLayout.Bounds bounds = placement(entry.id).bounds();
            boolean onAScreen = bounds != null
                    && !Screen.getScreensForRectangle(bounds.x(), bounds.y(), 1, 1).isEmpty();
            window.setX(onAScreen ? bounds.x() : owner.getX() + FLOATING_OFFSET);
            window.setY(onAScreen ? bounds.y() : owner.getY() + FLOATING_OFFSET);
            entry.window = window;
        }
        entry.window.getScene().setRoot(entry.holder);
        entry.window.sizeToScene();
        if (owner.isShowing()) {
            entry.window.show();
        }
    }

    private void closeWindow(Entry entry) {
        Stage window = entry.window;
        entry.window = null;
        rememberWindow(entry.id, window);
        window.getScene().setRoot(new StackPane()); // the bar goes back into the main window
        window.hide();
    }

    private void rememberWindow(String id, Stage window) {
        dock.keep(layout -> layout.withBar(id, layout.bar(id).bounds(
                new DockLayout.Bounds(window.getX(), window.getY(), window.getWidth(), window.getHeight()))));
    }

    // ---- The menu at the grip ----

    private ContextMenu menu(Entry entry) {
        DockLayout.BarPlacement placement = placement(entry.id);
        ContextMenu menu = new ContextMenu();
        ToggleGroup sides = new ToggleGroup();
        Stream.of(DockLayout.Side.values()).filter(entry.sides::contains).forEach(side -> {
            RadioMenuItem item = new RadioMenuItem(Messages.get(side.messageKey()));
            item.setToggleGroup(sides);
            item.setSelected(!placement.floating() && placement.side() == side);
            item.setOnAction(event -> place(entry.id, placement(entry.id).at(side)));
            menu.getItems().add(item);
        });
        MenuItem floating =
                new MenuItem(Messages.get(placement.floating() ? MessageKey.DOCKBAR_DOCK : MessageKey.DOCKBAR_FLOAT));
        floating.setOnAction(event -> place(entry.id, placement(entry.id).floating(!placement.floating())));
        MenuItem hide = new MenuItem(Messages.get(MessageKey.DOCKBAR_HIDE));
        hide.setOnAction(event -> place(entry.id, placement(entry.id).shown(false)));
        menu.getItems().addAll(new SeparatorMenuItem(), floating, hide);
        return menu;
    }

    // ---- Dragging by the grip ----

    private void dragWithGrip(Entry entry) {
        entry.grip.addEventHandler(MouseEvent.MOUSE_PRESSED, event -> {
            if (event.getButton() == MouseButton.PRIMARY) {
                pressedAt.put(entry.id, new Point2D(event.getScreenX(), event.getScreenY()));
                if (entry.window != null) { // floating: the grip moves the window
                    pressedAt.put(entry.id, new Point2D(event.getScreenX() - entry.window.getX(),
                            event.getScreenY() - entry.window.getY()));
                }
                event.consume();
            }
        });
        entry.grip.addEventHandler(MouseEvent.MOUSE_DRAGGED, event -> {
            Point2D pressed = pressedAt.get(entry.id);
            if (pressed == null) {
                return;
            }
            if (entry.window != null) {
                entry.window.setX(event.getScreenX() - pressed.getX());
                entry.window.setY(event.getScreenY() - pressed.getY());
            } else {
                sideAt(entry, event.getScreenX(), event.getScreenY())
                        .ifPresentOrElse(this::showMarker, () -> marker.setVisible(false));
            }
            event.consume();
        });
        entry.grip.addEventHandler(MouseEvent.MOUSE_RELEASED, event -> {
            Point2D pressed = pressedAt.remove(entry.id);
            marker.setVisible(false);
            if (pressed == null) {
                return;
            }
            if (entry.window != null) {
                rememberWindow(entry.id, entry.window);
            } else if (pressed.distance(event.getScreenX(), event.getScreenY()) > DRAG_DISTANCE) {
                sideAt(entry, event.getScreenX(), event.getScreenY()).ifPresentOrElse(side -> {
                    if (side != placement(entry.id).side()) {
                        place(entry.id, placement(entry.id).at(side));
                    }
                }, () -> { // outside the window: it floats there
                    dock.keep(layout -> layout.withBar(entry.id, layout.bar(entry.id).bounds(
                            new DockLayout.Bounds(event.getScreenX(), event.getScreenY(), 1, 1))));
                    place(entry.id, placement(entry.id).floating(true));
                });
            }
            event.consume();
        });
    }

    /** The allowed side of the window nearest to a point on the screen; none outside the window. */
    private Optional<DockLayout.Side> sideAt(Entry entry, double screenX, double screenY) {
        Point2D local = root.screenToLocal(screenX, screenY);
        double width = root.getWidth();
        double height = root.getHeight();
        if (local == null || local.getX() < 0 || local.getY() < 0 || local.getX() > width || local.getY() > height) {
            return Optional.empty();
        }
        Map<DockLayout.Side, Double> distance = new HashMap<>();
        distance.put(DockLayout.Side.LEFT, local.getX() / width);
        distance.put(DockLayout.Side.RIGHT, 1 - local.getX() / width);
        distance.put(DockLayout.Side.TOP, local.getY() / height);
        distance.put(DockLayout.Side.BOTTOM, 1 - local.getY() / height);
        return distance.entrySet().stream().filter(side -> entry.sides.contains(side.getKey()))
                .min(Map.Entry.comparingByValue()).map(Map.Entry::getKey);
    }

    /** A strip along the side where the bar would go. */
    private void showMarker(DockLayout.Side side) {
        double width = root.getWidth();
        double height = root.getHeight();
        switch (side) {
            case TOP -> marker.resizeRelocate(0, 0, width, MARKER_THICKNESS);
            case BOTTOM -> marker.resizeRelocate(0, height - MARKER_THICKNESS, width, MARKER_THICKNESS);
            case LEFT -> marker.resizeRelocate(0, 0, MARKER_THICKNESS, height);
            case RIGHT -> marker.resizeRelocate(width - MARKER_THICKNESS, 0, MARKER_THICKNESS, height);
        }
        marker.setVisible(true);
    }
}
