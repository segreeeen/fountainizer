package at.felixb.fountainizer.ui.editorui.dock;

import javafx.geometry.BoundingBox;
import javafx.geometry.Bounds;
import javafx.geometry.Dimension2D;
import javafx.geometry.Point2D;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Where a dragged pane lands, for a window 1000 wide and 600 high. */
class DropTargetTest {

    /** The panes "a" and "b" stacked at the left, 200 wide, each 300 high; "c" alone at the right. */
    private static final Map<DockLayout.Side, List<String>> DOCKED = Map.of(
            DockLayout.Side.LEFT, List.of("a", "b"),
            DockLayout.Side.RIGHT, List.of("c"),
            DockLayout.Side.TOP, List.of(),
            DockLayout.Side.BOTTOM, List.of());
    private static final Map<String, Bounds> SHOWN = Map.of(
            "a", new BoundingBox(0, 0, 200, 300),
            "b", new BoundingBox(0, 300, 200, 300),
            "c", new BoundingBox(700, 0, 300, 600));

    private static final Set<DockLayout.Side> ALL = EnumSet.allOf(DockLayout.Side.class);
    private static final Dimension2D WINDOW = new Dimension2D(1000, 600);

    private static Optional<DropTarget> at(String dragged, double x, double y) {
        return DropTarget.at(dragged, DOCKED, SHOWN, ALL, WINDOW, new Point2D(x, y));
    }

    @Test
    void overAPaneItGoesBeforeOrAfterIt() {
        // low in "b", where the bottom of the window is nearer than the left: still at the left, after "b"
        DropTarget after = at("c", 150, 560).orElseThrow();
        assertEquals(DockLayout.Side.LEFT, after.side());
        assertEquals(2, after.index());
        assertEquals(Optional.of(new BoundingBox(0, 594, 200, 6)), after.line(), "at the end, inside the panes");

        DropTarget before = at("c", 100, 350).orElseThrow();
        assertEquals(DockLayout.Side.LEFT, before.side());
        assertEquals(1, before.index());
        assertEquals(Optional.of(new BoundingBox(0, 297, 200, 6)), before.line(), "between a and b");
    }

    @Test
    void aPaneOfTheSameSideCountsWithoutItself() {
        // "a" dragged into the second half of "b": after "b", which is the first place among the others
        DropTarget target = at("a", 100, 500).orElseThrow();
        assertEquals(DockLayout.Side.LEFT, target.side());
        assertEquals(1, target.index());
        assertEquals(Optional.of(new BoundingBox(0, 594, 200, 6)), target.line());
    }

    @Test
    void whereThePaneIsAlreadyIsNoTarget() {
        assertEquals(Optional.empty(), at("a", 100, 50), "over itself, first half");
        assertEquals(Optional.empty(), at("a", 100, 250), "over itself, second half");
        assertEquals(Optional.empty(), at("a", 100, 350), "before b, where it is");
        assertEquals(Optional.empty(), at("c", 900, 300), "alone at its side");
        assertEquals(Optional.empty(), at("a", 250, 300), "nearest the left, before b");
    }

    @Test
    void elsewhereItGoesToTheNearestSide() {
        DropTarget top = at("c", 500, 20).orElseThrow();
        assertEquals(DockLayout.Side.TOP, top.side());
        assertEquals(0, top.index());
        assertEquals(Optional.empty(), top.line(), "no pane at the top: the whole side is marked");

        // over the editor, nearest to the left: after the panes there whose middle is above the point
        DropTarget left = at("c", 250, 200).orElseThrow();
        assertEquals(DockLayout.Side.LEFT, left.side());
        assertEquals(1, left.index());
    }

    @Test
    void aSideWithCollapsedPanesOnlyIsMarkedWhole() {
        Map<DockLayout.Side, List<String>> docked = Map.of(DockLayout.Side.LEFT, List.of("a", "b"));
        DropTarget target = DropTarget.at("c", docked, Map.of(), ALL, WINDOW, new Point2D(10, 10)).orElseThrow();
        assertEquals(DockLayout.Side.LEFT, target.side());
        assertEquals(2, target.index());
        assertEquals(Optional.empty(), target.line());
    }

    @Test
    void onlyTheAllowedSidesCount() {
        Set<DockLayout.Side> topAndBottom = EnumSet.of(DockLayout.Side.TOP, DockLayout.Side.BOTTOM);
        // over "b" at the left, which is not allowed, and nearer to the bottom than to the top
        DropTarget target = DropTarget.at("c", DOCKED, SHOWN, topAndBottom, WINDOW, new Point2D(100, 400))
                .orElseThrow();
        assertEquals(DockLayout.Side.BOTTOM, target.side());
        assertEquals(Optional.empty(), DropTarget.at("c", DOCKED, SHOWN, Set.of(), WINDOW, new Point2D(100, 400)));
    }
}
