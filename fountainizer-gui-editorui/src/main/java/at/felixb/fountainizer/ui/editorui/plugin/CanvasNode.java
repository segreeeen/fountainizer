package at.felixb.fountainizer.ui.editorui.plugin;

import at.felixb.fountainizer.plugin.action.Key;
import at.felixb.fountainizer.plugin.action.Modifier;
import at.felixb.fountainizer.plugin.component.Color;
import at.felixb.fountainizer.plugin.drawing.CanvasKeyEvent;
import at.felixb.fountainizer.plugin.drawing.CanvasMouseEvent;
import at.felixb.fountainizer.plugin.drawing.Drawing;
import at.felixb.fountainizer.plugin.drawing.MouseButton;
import at.felixb.fountainizer.plugin.drawing.Shape;
import javafx.application.Platform;
import javafx.geometry.Orientation;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.input.InputEvent;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.Region;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Line;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.SVGPath;
import javafx.scene.text.Text;
import javafx.scene.transform.Scale;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/**
 * A canvas of a plugin: the shapes of its drawing as JavaFX shapes, scaled evenly to the width it is given. Its
 * height follows from the drawing. A new drawing is shown at most once for each frame. The mouse and the keyboard go
 * to the plugin on its thread, with positions in the units of the drawing.
 */
final class CanvasNode extends Region {

    /** The width before it is laid out, in pixels for each unit of the drawing. */
    private static final double MIN_WIDTH = 40;
    /** The keys of the plugin API by the keys of JavaFX. */
    private static final Map<KeyCode, Key> KEYS = new HashMap<>();

    static {
        for (Key key : Key.values()) {
            KEYS.put(PluginCommand.code(key), key);
        }
    }

    private final Group shapes = new Group();
    private final Scale scale = new Scale(1, 1);
    private final Rectangle clip = new Rectangle();
    private final FrameCoalescer<Drawing> frames;
    private final Executor pluginThread;
    private final Consumer<CanvasMouseEvent> onMouse;
    private final Consumer<CanvasKeyEvent> onKey;
    /** The newest drag the plugin has not got yet; it gets only the newest. */
    private final AtomicReference<CanvasMouseEvent> pendingDrag = new AtomicReference<>();
    private Drawing drawing;

    /**
     * @param pluginThread where the plugin is told what the mouse and the keyboard do
     * @param onMouse      told what the mouse does, if the plugin wants to know
     * @param onKey        told what the keyboard does, if the plugin wants to know
     */
    CanvasNode(Executor pluginThread, Optional<Consumer<CanvasMouseEvent>> onMouse,
               Optional<Consumer<CanvasKeyEvent>> onKey) {
        this.pluginThread = pluginThread;
        this.onMouse = onMouse.orElse(null);
        this.onKey = onKey.orElse(null);
        this.frames = new FrameCoalescer<>(this::withNextFrame, this::draw);
        shapes.getTransforms().add(scale);
        getChildren().add(shapes);
        setClip(clip);
        setMaxWidth(Double.MAX_VALUE);
        if (this.onMouse != null || this.onKey != null) {
            setOnMousePressed(event -> {
                if (this.onKey != null) {
                    requestFocus();
                }
                mouse(event, CanvasMouseEvent.Kind.PRESSED, 0);
            });
        }
        if (this.onMouse != null) {
            setOnMouseDragged(event -> mouse(event, CanvasMouseEvent.Kind.DRAGGED, 0));
            setOnMouseReleased(event -> mouse(event, CanvasMouseEvent.Kind.RELEASED, 0));
            setOnMouseClicked(event -> {
                if (event.isStillSincePress()) {
                    mouse(event, CanvasMouseEvent.Kind.CLICKED, event.getClickCount());
                }
            });
            setOnScroll(this::wheel);
        }
        if (this.onKey != null) {
            setFocusTraversable(true);
            addEventHandler(KeyEvent.KEY_PRESSED, event -> key(event, CanvasKeyEvent.Kind.PRESSED));
            addEventHandler(KeyEvent.KEY_RELEASED, event -> key(event, CanvasKeyEvent.Kind.RELEASED));
            addEventHandler(KeyEvent.KEY_TYPED, event -> key(event, CanvasKeyEvent.Kind.TYPED));
        }
    }

    /** Shows {@code drawing} with the next frame, unless a newer one comes before. */
    void show(Drawing drawing) {
        frames.submit(drawing);
    }

    /** The drawing shown now; null before the first. */
    Drawing drawing() {
        return drawing;
    }

    /** The shapes shown now, the first one at the bottom. */
    List<Node> shapeNodes() {
        return shapes.getChildren();
    }

    private void draw(Drawing newest) {
        drawing = newest;
        shapes.getChildren().setAll(newest == null ? List.of()
                : newest.shapes().stream().map(CanvasNode::node).toList());
        requestLayout();
    }

    /** Runs {@code frame} with the next frame of the window; before the canvas is in a window, soon. */
    private void withNextFrame(Runnable frame) {
        Scene scene = getScene();
        if (scene == null) {
            Platform.runLater(frame);
            return;
        }
        scene.addPreLayoutPulseListener(new Runnable() {
            @Override
            public void run() {
                scene.removePreLayoutPulseListener(this);
                frame.run();
            }
        });
        Platform.requestNextPulse();
    }

    // ---- Shapes ----

    /** {@code shape} as a JavaFX shape, in the units of the drawing; its id is its user data. */
    static javafx.scene.shape.Shape node(Shape shape) {
        List<Double> n = shape.numbers();
        javafx.scene.shape.Shape node = switch (shape.kind()) {
            case LINE -> new Line(n.get(0), n.get(1), n.get(2), n.get(3));
            case RECT -> new Rectangle(n.get(0), n.get(1), n.get(2), n.get(3));
            case CIRCLE -> new Circle(n.get(0), n.get(1), n.get(2));
            case PATH -> {
                SVGPath path = new SVGPath();
                path.setContent(shape.content().orElse(""));
                yield path;
            }
            case TEXT -> new Text(n.get(0), n.get(1), shape.content().orElse(""));
        };
        StringBuilder style = new StringBuilder();
        style.append("-fx-fill: ").append(shape.fillColor().map(CanvasNode::css).orElse("transparent")).append(';');
        style.append(" -fx-stroke: ").append(shape.strokeColor().map(CanvasNode::css).orElse("transparent"))
                .append(';');
        style.append(String.format(Locale.ROOT, " -fx-stroke-width: %s;", shape.strokeWidth()));
        if (shape.kind() == Shape.Kind.TEXT) {
            style.append(String.format(Locale.ROOT, " -fx-font-size: %spx;", n.get(2)));
        }
        node.setStyle(style.toString());
        node.setUserData(shape.id().orElse(null));
        return node;
    }

    /** {@code color} for CSS: a color of the palette by its looked-up name, so it follows the palette. */
    private static String css(Color color) {
        return PluginScript.css(color);
    }

    /** The id of the top shape at {@code (x, y)} of the drawing that has one, if any. */
    static Optional<String> shapeAt(List<? extends Node> nodes, double x, double y) {
        for (int i = nodes.size() - 1; i >= 0; i--) { // from the top
            Node node = nodes.get(i);
            if (node.getUserData() instanceof String id && node.contains(x, y)) {
                return Optional.of(id);
            }
        }
        return Optional.empty();
    }

    // ---- Layout ----

    /** Pixels for each unit of the drawing at {@code width} pixels. */
    static double scaleFor(double width, Drawing drawing) {
        return drawing == null ? 1 : width / drawing.width();
    }

    @Override
    public Orientation getContentBias() {
        return Orientation.HORIZONTAL;
    }

    @Override
    protected double computePrefWidth(double height) {
        return drawing == null ? MIN_WIDTH : Math.max(MIN_WIDTH, drawing.width());
    }

    @Override
    protected double computeMinWidth(double height) {
        return MIN_WIDTH;
    }

    @Override
    protected double computePrefHeight(double width) {
        double w = width > 0 ? width : computePrefWidth(-1);
        return drawing == null ? 0 : w * drawing.height() / drawing.width();
    }

    @Override
    protected double computeMinHeight(double width) {
        return computePrefHeight(width);
    }

    @Override
    protected void layoutChildren() {
        double s = scaleFor(getWidth(), drawing);
        scale.setX(s);
        scale.setY(s);
        clip.setWidth(getWidth());
        clip.setHeight(getHeight());
    }

    // ---- Mouse and keyboard ----

    private void mouse(MouseEvent event, CanvasMouseEvent.Kind kind, int clickCount) {
        if (onMouse == null || drawing == null) {
            return;
        }
        double s = scaleFor(getWidth(), drawing);
        double x = event.getX() / s;
        double y = event.getY() / s;
        tell(new CanvasMouseEvent(kind, x, y, shapeAt(shapes.getChildren(), x, y), button(event), clickCount, 0,
                modifiers(event)));
    }

    private void wheel(ScrollEvent event) {
        if (drawing == null || event.getDeltaY() == 0) {
            return;
        }
        double s = scaleFor(getWidth(), drawing);
        double x = event.getX() / s;
        double y = event.getY() / s;
        double perNotch = event.getMultiplierY() > 0 ? event.getMultiplierY() : 40;
        tell(new CanvasMouseEvent(CanvasMouseEvent.Kind.WHEEL, x, y, shapeAt(shapes.getChildren(), x, y),
                MouseButton.NONE, 0, event.getDeltaY() / perNotch, modifiers(event)));
        event.consume();
    }

    /** Tells the plugin on its thread; of the drags it has not got yet, only the newest. */
    private void tell(CanvasMouseEvent event) {
        if (event.kind() == CanvasMouseEvent.Kind.DRAGGED) {
            if (pendingDrag.getAndSet(event) == null) {
                pluginThread.execute(() -> {
                    CanvasMouseEvent newest = pendingDrag.getAndSet(null);
                    if (newest != null) {
                        onMouse.accept(newest);
                    }
                });
            }
            return;
        }
        pluginThread.execute(() -> onMouse.accept(event));
    }

    private void key(KeyEvent event, CanvasKeyEvent.Kind kind) {
        Set<Modifier> modifiers = modifiers(event);
        if (kind == CanvasKeyEvent.Kind.TYPED) {
            String text = event.getCharacter();
            if (text.isEmpty() || text.chars().allMatch(Character::isISOControl)) {
                return;
            }
            CanvasKeyEvent typed = new CanvasKeyEvent(kind, Optional.empty(), text, modifiers);
            pluginThread.execute(() -> onKey.accept(typed));
        } else {
            CanvasKeyEvent told = new CanvasKeyEvent(kind, Optional.ofNullable(KEYS.get(event.getCode())), "",
                    modifiers);
            pluginThread.execute(() -> onKey.accept(told));
        }
        event.consume(); // the keys belong to the canvas while it has the keyboard, the arrows too
    }

    private static MouseButton button(MouseEvent event) {
        return switch (event.getButton()) {
            case PRIMARY -> MouseButton.PRIMARY;
            case SECONDARY -> MouseButton.SECONDARY;
            case MIDDLE -> MouseButton.MIDDLE;
            default -> MouseButton.NONE;
        };
    }

    private static Set<Modifier> modifiers(InputEvent event) {
        Set<Modifier> modifiers = EnumSet.noneOf(Modifier.class);
        boolean shortcut;
        boolean alt;
        boolean shift;
        switch (event) {
            case MouseEvent mouse -> {
                shortcut = mouse.isShortcutDown();
                alt = mouse.isAltDown();
                shift = mouse.isShiftDown();
            }
            case ScrollEvent scroll -> {
                shortcut = scroll.isShortcutDown();
                alt = scroll.isAltDown();
                shift = scroll.isShiftDown();
            }
            case KeyEvent key -> {
                shortcut = key.isShortcutDown();
                alt = key.isAltDown();
                shift = key.isShiftDown();
            }
            default -> {
                return modifiers;
            }
        }
        if (shortcut) {
            modifiers.add(Modifier.SHORTCUT);
        }
        if (alt) {
            modifiers.add(Modifier.ALT);
        }
        if (shift) {
            modifiers.add(Modifier.SHIFT);
        }
        return modifiers;
    }
}
