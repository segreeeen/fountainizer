package at.felixb.fountainizer.ui.editorui.common;

import at.felixb.fountainizer.ui.editorui.dock.DockLayout;
import at.felixb.fountainizer.ui.editorui.dock.DockablePane;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.SVGPath;

import java.util.List;
import java.util.stream.Stream;

/**
 * The drawn symbols of the editor, each on a square of {@link #SIZE} px: in the header of a dockable pane
 * ({@link DockablePane}) and for the actions in the lists of the script details. Drawn as shapes so they do not
 * depend on a font; each is a few SVG paths, colored by editor.css: frames in the color of the text, what they point
 * out in the accent of the palette, strokes as lines.
 * <p>
 * Coordinates end in .5 where a 1 px stroke runs along them, so it lies on whole pixels and stays sharp.
 */
public enum Icon {

    /** A window whose side is filled: docked there. */
    DOCKED_LEFT(frame("M1.5 2.5h13v11h-13z"), accent("M1.5 2.5h5v11h-5z")),
    DOCKED_RIGHT(frame("M1.5 2.5h13v11h-13z"), accent("M9.5 2.5h5v11h-5z")),
    DOCKED_TOP(frame("M1.5 2.5h13v11h-13z"), accent("M1.5 2.5h13v4.5h-13z")),
    DOCKED_BOTTOM(frame("M1.5 2.5h13v11h-13z"), accent("M1.5 9h13v4.5h-13z")),
    /** A window in front of another: in a window of its own. */
    FLOATING(frame("M1.5 5.5h9v8h-9z"), accent("M5.5 2.5h9v7h-9z")),
    /** A clapperboard: the scenes. */
    SCENES(frame("M1.5 6.5h13v8h-13z"), accent("M1.5 2.5h13v3h-13z"), line("M5 2.5L4 5.5M9 2.5L8 5.5M13 2.5L12 5.5")),
    /** An outline, each level indented below the one before: the sections. */
    SECTIONS(accent("M1.5 2h3v3h-3z"), line("M6 3.5H14.5M3 5V12.5H5.5M3 8.5H5.5"), frame("M5.5 7h9v3h-9zM5.5 11h9v3h-9z")),
    /** A person, head and shoulders: the characters. */
    CHARACTERS(accent("M5 5a3 3 0 1 0 6 0a3 3 0 1 0 -6 0"), frame("M13.5 15A5.5 6 0 0 0 2.5 15")),
    /** A page with lines: the notes. */
    NOTES(frame("M3.5 1.5h9v13h-9z"), line("M5.5 5H10.5M5.5 8H10.5M5.5 11H8.5")),
    /** A piece of a puzzle: a view of a plugin without a symbol of its own. */
    PLUGIN(frame("M2.5 5.5h3.25a1.75 1.75 0 1 1 3.5 0h3.25v3.25a1.75 1.75 0 1 1 0 3.5v2.75h-10z")),
    /** Two lines running into one arrow: merge (a probable typo into its character). */
    MERGE(line("M2 3L7.5 8L2 13M7.5 8H14M11 5L14 8L11 11")),
    /** A cross: hide a pane, or leave a hint and do not ask again. */
    CROSS(line("M4 4L12 12M12 4L4 12")),

    /** A padlock: the script can only be read, or a name can be changed only after opening it. */
    LOCK(frame("M3.5 7.5h9v7h-9z"), line("M5.5 7.5V5a2.5 2.5 0 0 1 5 0v2.5")),

    /** An open padlock: a name is being changed. */
    UNLOCKED(frame("M1.5 7.5h9v7h-9z"), line("M8.5 7.5V5a2.5 2.5 0 0 1 5 0v1"));

    /** Width and height of every symbol. */
    static final double SIZE = 16;

    private final List<Part> parts;

    Icon(Part... parts) {
        this.parts = List.of(parts);
    }

    /** How a path of a symbol is colored, by the style class it gets. */
    public enum Role {
        /** An outline in the color of the text. */
        FRAME("dock-icon-frame"),
        /** Filled in the accent color of the palette. */
        ACCENT("dock-icon-accent"),
        /** Strokes in the color of the text. */
        LINE("dock-icon-line");

        private final String styleClass;

        Role(String styleClass) {
            this.styleClass = styleClass;
        }
    }

    /** One path of a symbol, in SVG notation, with how it is colored. */
    public record Part(String path, Role role) {
    }

    private static Part frame(String path) {
        return new Part(path, Role.FRAME);
    }

    private static Part accent(String path) {
        return new Part(path, Role.ACCENT);
    }

    private static Part line(String path) {
        return new Part(path, Role.LINE);
    }

    /** The symbol for a pane docked at {@code side}. */
    public static Icon docked(DockLayout.Side side) {
        return switch (side) {
            case LEFT -> DOCKED_LEFT;
            case RIGHT -> DOCKED_RIGHT;
            case TOP -> DOCKED_TOP;
            case BOTTOM -> DOCKED_BOTTOM;
        };
    }

    /** A new node of the symbol, on a square of {@link #SIZE}, so every symbol takes the same room. */
    public Node node() {
        return draw(parts);
    }

    /**
     * A symbol that is not one of the editor's, such as a plugin's: drawn the same way, on a square of
     * {@link #SIZE}.
     */
    public static Node draw(List<Part> parts) {
        Rectangle room = new Rectangle(0, 0, SIZE, SIZE);
        room.setFill(null);
        room.setStroke(null);
        Stream<Node> paths = parts.stream().map(part -> {
            SVGPath path = new SVGPath();
            path.setContent(part.path());
            path.getStyleClass().add(part.role().styleClass);
            return path;
        });
        return new Group(Stream.concat(Stream.of(room), paths).toArray(Node[]::new));
    }
}
