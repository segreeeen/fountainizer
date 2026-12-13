package at.felixb.fountainizer.ui.editorui.dock;

import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.layout.Region;

/**
 * Shows where something dragged lands while it is dragged: a see-through strip along a side, or a line between the
 * panes at a side. It lies over what it marks, in the same parent, and lets the mouse through.
 */
final class DropMarker {

    private static final String STYLE_CLASS = "dock-drop-marker";
    /** The marker as a line between two panes. */
    private static final String BETWEEN_STYLE_CLASS = "between";

    private final Region region = new Region();

    DropMarker() {
        region.getStyleClass().add(STYLE_CLASS);
        region.setManaged(false);
        region.setMouseTransparent(true);
        region.setVisible(false);
    }

    /** What to put over the marked area, last, so that it is on top. */
    Node node() {
        return region;
    }

    /** A strip along {@code side} of an area {@code width} by {@code height}, {@code thickness} thick. */
    void showStrip(DockLayout.Side side, double width, double height, double thickness) {
        region.getStyleClass().remove(BETWEEN_STYLE_CLASS);
        switch (side) {
            case TOP -> region.resizeRelocate(0, 0, width, thickness);
            case BOTTOM -> region.resizeRelocate(0, height - thickness, width, thickness);
            case LEFT -> region.resizeRelocate(0, 0, thickness, height);
            case RIGHT -> region.resizeRelocate(width - thickness, 0, thickness, height);
        }
        region.setVisible(true);
    }

    /** A line at {@code bounds}, as {@link DropTarget#line()} gives it. */
    void showLine(Bounds bounds) {
        if (!region.getStyleClass().contains(BETWEEN_STYLE_CLASS)) {
            region.getStyleClass().add(BETWEEN_STYLE_CLASS);
        }
        region.resizeRelocate(bounds.getMinX(), bounds.getMinY(), bounds.getWidth(), bounds.getHeight());
        region.setVisible(true);
    }

    void hide() {
        region.setVisible(false);
    }
}
