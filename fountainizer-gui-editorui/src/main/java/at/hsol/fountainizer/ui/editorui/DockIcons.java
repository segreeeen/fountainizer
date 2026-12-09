package at.hsol.fountainizer.ui.editorui;

import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.shape.Arc;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Line;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.Shape;

/**
 * The symbols in the header of a dockable pane ({@link DockablePane}) and of the actions in the lists of the script
 * details, 16 px, drawn as shapes so they do not depend
 * on a font. Colored by editor.css: the frames in the color of the text, what they point out in the accent of the
 * palette.
 */
final class DockIcons {

    private static final double SIZE = 16;
    private static final String FRAME = "dock-icon-frame";
    private static final String ACCENT = "dock-icon-accent";
    private static final String LINE = "dock-icon-line";

    private DockIcons() {
    }

    /** A window whose {@code side} is filled: docked there. */
    static Node side(DockLayout.Side side) {
        Rectangle frame = shape(new Rectangle(1.5, 2.5, 13, 11), FRAME);
        Rectangle strip = switch (side) {
            case LEFT -> new Rectangle(1.5, 2.5, 5, 11);
            case RIGHT -> new Rectangle(9.5, 2.5, 5, 11);
            case TOP -> new Rectangle(1.5, 2.5, 13, 4.5);
            case BOTTOM -> new Rectangle(1.5, 9, 13, 4.5);
        };
        return icon(frame, shape(strip, ACCENT));
    }

    /** A window in front of another: in a window of its own. */
    static Node floating() {
        return icon(shape(new Rectangle(1.5, 5.5, 9, 8), FRAME), shape(new Rectangle(5.5, 2.5, 9, 7), ACCENT));
    }

    /** A clapperboard: the scenes (spec, 4.25). */
    static Node scenes() {
        return icon(shape(new Rectangle(1.5, 6.5, 13, 8), FRAME), shape(new Rectangle(1.5, 2.5, 13, 3), ACCENT),
                shape(new Line(5, 2.5, 4, 5.5), LINE), shape(new Line(9, 2.5, 8, 5.5), LINE),
                shape(new Line(13, 2.5, 12, 5.5), LINE));
    }

    /** A person: the characters (spec, 4.26). */
    static Node characters() {
        Arc body = new Arc(8, 15, 5.5, 6, 0, 180);
        body.setType(ArcType.OPEN);
        return icon(shape(new Circle(8, 5, 3), ACCENT), shape(body, FRAME));
    }

    /** Two lines running into one arrow: merge (a probable typo into its character; spec, 4.44). */
    static Node merge() {
        return icon(shape(new Line(2, 3, 7.5, 8), LINE), shape(new Line(2, 13, 7.5, 8), LINE),
                shape(new Line(7.5, 8, 14, 8), LINE), shape(new Line(11, 5, 14, 8), LINE),
                shape(new Line(11, 11, 14, 8), LINE));
    }

    /** A cross: leave it, do not ask again (spec, 4.44). */
    static Node dismiss() {
        return icon(shape(new Line(4, 4, 12, 12), LINE), shape(new Line(12, 4, 4, 12), LINE));
    }

    /** A page with lines: the notes (spec, 4.19). */
    static Node notes() {
        return icon(shape(new Rectangle(3.5, 1.5, 9, 13), FRAME),
                shape(new Line(5.5, 5, 10.5, 5), LINE), shape(new Line(5.5, 8, 10.5, 8), LINE),
                shape(new Line(5.5, 11, 8.5, 11), LINE));
    }

    /** A cross: hidden. */
    static Node hide() {
        return icon(shape(new Line(4, 4, 12, 12), LINE), shape(new Line(12, 4, 4, 12), LINE));
    }

    private static <T extends Shape> T shape(T shape, String styleClass) {
        shape.getStyleClass().add(styleClass);
        return shape;
    }

    /** The shapes on a square of {@link #SIZE}, so every symbol takes the same room. */
    private static Node icon(Node... shapes) {
        Rectangle room = new Rectangle(0, 0, SIZE, SIZE);
        room.setFill(null);
        room.setStroke(null);
        Group icon = new Group(room);
        icon.getChildren().addAll(shapes);
        return icon;
    }
}
