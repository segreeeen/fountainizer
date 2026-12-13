package at.felixb.fountainizer.ui.editorui.dock;

import javafx.geometry.BoundingBox;
import javafx.geometry.Bounds;
import javafx.geometry.Dimension2D;
import javafx.geometry.Point2D;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Where a dragged pane lands when it is dropped: at a side, at a place among the panes there, and the line that marks
 * that place while it is dragged.
 * <p>
 * Only sides the dragged pane may be docked at count. Over an open docked pane at such a side, the dragged one goes
 * to that side: before the pane if the point is in its first half, else after it. Elsewhere it goes to the allowed
 * side of the window nearest to the point, after the panes there whose middle is before the point.
 * <p>
 * A place that is where the dragged pane is already is no target: dropped there, the pane stays, and no marker shows
 * it. Its own side has two such places, before and after itself.
 *
 * @param side  the side it is docked at
 * @param index its place among the other panes at that side, as {@link DockLayout#dockedAt} takes it
 * @param line  the line between the panes where it lands; none if the side shows no open pane, then the whole
 *              side is marked
 */
record DropTarget(DockLayout.Side side, int index, Optional<Bounds> line) {

    /** How thick the line is, in px. */
    static final double LINE = 6;

    /**
     * @param dragged the pane being dragged
     * @param docked  the panes docked at each side, from the left or the top, the dragged one among them if it is
     *                docked; as {@link DockLayout#docked} gives them
     * @param shown   where the open docked panes are drawn, by id, in the coordinates of the area
     * @param allowed the sides the dragged pane may be docked at
     * @param area    the size of the area the panes are in, its top left corner at 0, 0
     * @param point   where the mouse is, in the coordinates of the area
     * @return nothing if the pane is dropped where it is, or may be docked nowhere
     */
    static Optional<DropTarget> at(String dragged, Map<DockLayout.Side, List<String>> docked,
                                   Map<String, Bounds> shown, Set<DockLayout.Side> allowed, Dimension2D area,
                                   Point2D point) {
        return anyAt(dragged, docked, shown, allowed, area, point)
                .filter(target -> docked.getOrDefault(target.side(), List.of()).indexOf(dragged) != target.index());
    }

    /** Where the pane lands, also if that is where it is. */
    private static Optional<DropTarget> anyAt(String dragged, Map<DockLayout.Side, List<String>> docked,
                                              Map<String, Bounds> shown, Set<DockLayout.Side> allowed,
                                              Dimension2D area, Point2D point) {
        for (Map.Entry<DockLayout.Side, List<String>> entry : docked.entrySet()) {
            if (!allowed.contains(entry.getKey())) {
                continue;
            }
            List<String> ids = entry.getValue();
            for (int i = 0; i < ids.size(); i++) {
                Bounds bounds = shown.get(ids.get(i));
                if (bounds != null && bounds.contains(point)) {
                    boolean after = entry.getKey().horizontal() ? point.getX() > bounds.getCenterX()
                            : point.getY() > bounds.getCenterY();
                    return Optional.of(target(dragged, entry.getKey(), ids, shown, after ? i + 1 : i));
                }
            }
        }
        Optional<DockLayout.Side> side = DockLayout.Side.nearest(point.getX() / area.getWidth(),
                point.getY() / area.getHeight(), allowed);
        if (side.isEmpty()) {
            return Optional.empty();
        }
        DockLayout.Side nearest = side.get();
        List<String> ids = docked.getOrDefault(nearest, List.of());
        int before = ids.size();
        for (int i = 0; i < ids.size(); i++) {
            Bounds bounds = shown.get(ids.get(i));
            if (bounds != null && (nearest.horizontal() ? bounds.getCenterX() > point.getX()
                    : bounds.getCenterY() > point.getY())) {
                before = i;
                break;
            }
        }
        return Optional.of(target(dragged, nearest, ids, shown, before));
    }

    /** The target before {@code ids.get(place)}, or after all of them if {@code place} is their number. */
    private static DropTarget target(String dragged, DockLayout.Side side, List<String> ids, Map<String, Bounds> shown,
                                     int place) {
        int index = (int) ids.subList(0, place).stream().filter(id -> !id.equals(dragged)).count();
        return new DropTarget(side, index, line(side, ids, shown, place));
    }

    /**
     * The line at the start of the first open pane from {@code place} on, or at the end of the last one before it,
     * across all the open panes of the side.
     */
    private static Optional<Bounds> line(DockLayout.Side side, List<String> ids, Map<String, Bounds> shown,
                                         int place) {
        List<Bounds> drawn = ids.stream().filter(shown::containsKey).map(shown::get).toList();
        if (drawn.isEmpty()) {
            return Optional.empty();
        }
        double edge = ids.subList(place, ids.size()).stream().filter(shown::containsKey).findFirst()
                .map(id -> side.horizontal() ? shown.get(id).getMinX() : shown.get(id).getMinY())
                .orElseGet(() -> side.horizontal() ? drawn.getLast().getMaxX() : drawn.getLast().getMaxY());
        // inside the panes, so that a line at the edge of the window can be seen whole
        if (side.horizontal()) {
            double top = drawn.stream().mapToDouble(Bounds::getMinY).min().orElseThrow();
            double bottom = drawn.stream().mapToDouble(Bounds::getMaxY).max().orElseThrow();
            return Optional.of(new BoundingBox(within(edge, drawn.getFirst().getMinX(), drawn.getLast().getMaxX()),
                    top, LINE, bottom - top));
        }
        double left = drawn.stream().mapToDouble(Bounds::getMinX).min().orElseThrow();
        double right = drawn.stream().mapToDouble(Bounds::getMaxX).max().orElseThrow();
        return Optional.of(new BoundingBox(left, within(edge, drawn.getFirst().getMinY(), drawn.getLast().getMaxY()),
                right - left, LINE));
    }

    /** Where a line centered on {@code edge} starts, kept between {@code start} and {@code end}. */
    private static double within(double edge, double start, double end) {
        return Math.max(start, Math.min(edge - LINE / 2, end - LINE));
    }
}
