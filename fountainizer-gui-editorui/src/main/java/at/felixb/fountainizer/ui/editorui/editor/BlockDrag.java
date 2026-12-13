package at.felixb.fountainizer.ui.editorui.editor;

import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.ui.editorui.text.LineEdits;
import at.felixb.fountainizer.ui.editorui.text.ScriptEdits;
import javafx.animation.AnimationTimer;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.scene.Cursor;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import org.fxmisc.richtext.CodeArea;
import org.fxmisc.richtext.model.TwoDimensional;

import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Moves a block of lines with the mouse: pressed with Strg+Umschalt on a line, the block of that line is selected
 * and follows the mouse; a bar shows where it lands, between two blocks. Released, it moves there as one step for
 * undo; Escape or releasing where it is changes nothing. Near the top or bottom edge the text scrolls along.
 * Without Strg+Umschalt the mouse selects and drags text as in any text.
 */
final class BlockDrag {

    /** Height of the bar that shows where the block lands, in px. */
    private static final double MARKER = 4;
    /** How close to the top or bottom edge the mouse makes the text scroll, in px. */
    private static final double EDGE = 28;
    /** The most the text scrolls in one frame, in px. */
    private static final double MOST_SCROLL = 24;

    private final CodeArea area;
    private final Pane layer;
    private final Supplier<Map<Integer, LineType>> types;
    private final Consumer<ScriptEdits.Edit> move;
    private final Region marker = new Region();
    private final AnimationTimer scroller = new AnimationTimer() {
        @Override
        public void handle(long now) {
            scrollAtEdge();
        }
    };

    /** The block being dragged; null while none is. */
    private LineEdits.Block dragged;
    private OptionalInt target = OptionalInt.empty();
    /** The types of the lines when the drag started; the text does not change while it lasts. */
    private Map<Integer, LineType> lineTypes = Map.of();
    private int caretBefore;
    private int anchorBefore;
    private double sceneX;
    private double sceneY;
    /** The press started a drag: the click that ends it is not one on the text. */
    private boolean swallowClick;

    /**
     * Drags blocks in {@code area}; the bar is drawn on {@code layer}, which lies over it. {@code types} gives the
     * types of the lines as the script is parsed, {@code move} makes an edit as one step for undo.
     */
    BlockDrag(CodeArea area, Pane layer, Supplier<Map<Integer, LineType>> types, Consumer<ScriptEdits.Edit> move) {
        this.area = area;
        this.layer = layer;
        this.types = types;
        this.move = move;
        marker.getStyleClass().add("block-drop-marker");
        marker.setManaged(false);
        marker.setVisible(false);
        layer.getChildren().add(marker);
        area.addEventFilter(MouseEvent.MOUSE_PRESSED, this::pressed);
        area.addEventFilter(MouseEvent.MOUSE_DRAGGED, this::dragged);
        area.addEventFilter(MouseEvent.MOUSE_RELEASED, this::released);
        area.addEventFilter(MouseEvent.DRAG_DETECTED, event -> {
            if (dragged != null) {
                event.consume(); // no drag of the selected text
            }
        });
        area.addEventFilter(MouseEvent.MOUSE_CLICKED, event -> {
            if (swallowClick) {
                swallowClick = false;
                event.consume();
            }
        });
        area.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (dragged != null && event.getCode() == KeyCode.ESCAPE) {
                area.selectRange(anchorBefore, caretBefore);
                stop();
                event.consume();
            }
        });
    }

    private void pressed(MouseEvent event) {
        swallowClick = false;
        if (event.getButton() != MouseButton.PRIMARY || !event.isShortcutDown() || !event.isShiftDown()
                || !area.isEditable()) {
            return;
        }
        Map<Integer, LineType> parsed = types.get();
        Optional<LineEdits.Block> block = lineAt(event.getSceneX(), event.getSceneY())
                .flatMap(line -> LineEdits.blockAt(area.getText(), line, parsed));
        if (block.isEmpty()) {
            return;
        }
        event.consume();
        swallowClick = true;
        dragged = block.get();
        lineTypes = parsed;
        target = OptionalInt.empty();
        caretBefore = area.getCaretPosition();
        anchorBefore = area.getAnchor();
        area.requestFocus();
        area.selectRange(area.getAbsolutePosition(dragged.first(), 0),
                area.getAbsolutePosition(dragged.last(), area.getParagraphLength(dragged.last())));
        area.setCursor(Cursor.CLOSED_HAND);
        sceneX = event.getSceneX();
        sceneY = event.getSceneY();
        scroller.start();
    }

    private void dragged(MouseEvent event) {
        if (dragged == null) {
            return;
        }
        event.consume();
        sceneX = event.getSceneX();
        sceneY = event.getSceneY();
        update();
    }

    private void released(MouseEvent event) {
        if (dragged == null) {
            return;
        }
        event.consume();
        LineEdits.Block block = dragged;
        OptionalInt drop = target;
        stop();
        if (drop.isPresent()) {
            move.accept(LineEdits.moveTo(area.getText(), block, drop.getAsInt()));
        } else {
            area.selectRange(anchorBefore, caretBefore);
        }
    }

    private void stop() {
        dragged = null;
        target = OptionalInt.empty();
        scroller.stop();
        marker.setVisible(false);
        area.setCursor(null);
    }

    /** Finds where the block lands under the mouse and shows the bar there. */
    private void update() {
        target = OptionalInt.empty();
        Point2D local = area.sceneToLocal(sceneX, sceneY);
        double y = Math.clamp(local.getY(), 0, Math.max(0, area.getHeight() - 1));
        int offset = area.hit(Math.max(0, local.getX()), y).getInsertionIndex();
        int line = area.offsetToPosition(offset, TwoDimensional.Bias.Forward).getMajor();
        Optional<Bounds> bounds = lineBounds(line);
        if (bounds.isEmpty()) {
            marker.setVisible(false);
            return;
        }
        boolean upperHalf = local.getY() < bounds.get().getCenterY();
        target = LineEdits.dropLine(area.getText(), dragged, line, upperHalf, lineTypes);
        showMarker();
    }

    /** The bar in the empty line before the block the target is, or below the last block. */
    private void showMarker() {
        Optional<Double> y = target.isEmpty() ? Optional.empty() : markerY(target.getAsInt());
        Optional<Bounds> width = lineBounds(Math.min(target.orElse(0), area.getParagraphs().size() - 1));
        if (y.isEmpty() || width.isEmpty()) {
            marker.setVisible(false);
            return;
        }
        Bounds line = layer.sceneToLocal(area.localToScene(width.get()));
        double top = layer.sceneToLocal(area.localToScene(0, y.get())).getY();
        marker.resizeRelocate(line.getMinX(), top - MARKER / 2, line.getWidth(), MARKER);
        marker.setVisible(true);
    }

    /** The height of the bar for a block landing at {@code line}, in the coordinates of the text. */
    private Optional<Double> markerY(int line) {
        int lines = area.getParagraphs().size();
        if (line < lines) {
            if (line > 0 && area.getParagraph(line - 1).getText().isBlank()) {
                return lineBounds(line - 1).map(Bounds::getCenterY);
            }
            return lineBounds(line).map(Bounds::getMinY);
        }
        int last = lines - 1;
        while (last > 0 && area.getParagraph(last).getText().isBlank()) {
            last--;
        }
        if (last + 1 < lines) {
            return lineBounds(last + 1).map(Bounds::getCenterY);
        }
        return lineBounds(last).map(Bounds::getMaxY);
    }

    /** Scrolls while the mouse is near the top or bottom edge or beyond it, the more the closer. */
    private void scrollAtEdge() {
        if (dragged == null) {
            return;
        }
        double y = area.sceneToLocal(sceneX, sceneY).getY();
        double delta = 0;
        if (y < EDGE) {
            delta = -(EDGE - y);
        } else if (y > area.getHeight() - EDGE) {
            delta = y - (area.getHeight() - EDGE);
        }
        if (delta != 0) {
            area.scrollYBy(Math.clamp(delta / 2, -MOST_SCROLL, MOST_SCROLL));
            update();
        }
    }

    private Optional<Integer> lineAt(double x, double y) {
        Point2D local = area.sceneToLocal(x, y);
        try {
            int offset = area.hit(local.getX(), local.getY()).getInsertionIndex();
            return Optional.of(area.offsetToPosition(offset, TwoDimensional.Bias.Forward).getMajor());
        } catch (RuntimeException e) {
            return Optional.empty(); // nothing laid out
        }
    }

    /** Where the line is in the coordinates of the text; nothing if it is not on the screen. */
    private Optional<Bounds> lineBounds(int line) {
        try {
            return area.getParagraphBoundsOnScreen(line).map(area::screenToLocal);
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }
}
