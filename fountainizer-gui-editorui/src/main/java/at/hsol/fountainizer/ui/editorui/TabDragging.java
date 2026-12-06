package at.hsol.fountainizer.ui.editorui;

import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.SnapshotParameters;
import javafx.scene.control.TabPane;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.DataFormat;
import javafx.scene.input.DragEvent;
import javafx.scene.input.Dragboard;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;

import java.util.Comparator;
import java.util.List;

/**
 * Drag and drop of tabs, grabbed by their title:
 * <ul>
 *   <li>onto the tab bar of a window (the same or another): the tab goes there, between the tabs where it is
 *   dropped. While dragging over a tab bar, a marker shows that gap;</li>
 *   <li>anywhere else: the tab gets its own window at that place.</li>
 * </ul>
 */
final class TabDragging {

    /** Marks a drag as one of ours; other drops (text, files) are left alone. */
    private static final DataFormat TAB = new DataFormat("application/x-fountainizer-tab");
    /** The script being dragged; there is only one drag at a time. */
    private static ScriptDocument dragged;

    private static final String MARKER_STYLE_CLASS = "tab-drop-marker";
    private static final double MARKER_WIDTH = 3;

    private TabDragging() {
    }

    static void makeDraggable(ScriptDocument document, Workspace workspace) {
        Node handle = document.tabTitle();
        handle.setOnDragDetected(event -> {
            Dragboard dragboard = handle.startDragAndDrop(TransferMode.MOVE);
            ClipboardContent content = new ClipboardContent();
            content.put(TAB, "");
            dragboard.setContent(content);
            SnapshotParameters parameters = new SnapshotParameters();
            parameters.setFill(Color.TRANSPARENT);
            dragboard.setDragView(handle.snapshot(parameters, null));
            dragged = document;
            event.consume();
        });
        handle.setOnDragDone(event -> {
            if (dragged == document && event.getTransferMode() == null) { // dropped outside every tab bar
                workspace.moveToNewWindow(document, event.getScreenX(), event.getScreenY());
            }
            dragged = null;
            event.consume();
        });
    }

    /** Lets tabs be dropped onto the tab bar of the window. */
    static void acceptDrops(EditorWindow window, Workspace workspace) {
        TabPane tabs = window.tabPane();
        Region marker = new Region();
        marker.getStyleClass().add(MARKER_STYLE_CLASS);
        marker.setVisible(false);
        marker.setManaged(false); // placed and sized here; the layer would shrink it to its preferred size (0)
        window.dropMarkerLayer().getChildren().add(marker);

        tabs.addEventFilter(DragEvent.DRAG_OVER, event -> {
            if (isOurs(event) && isOverTabBar(tabs, event)) {
                event.acceptTransferModes(TransferMode.MOVE);
                showMarker(marker, tabs, event.getSceneX());
                event.consume();
            } else {
                marker.setVisible(false);
            }
        });
        tabs.addEventFilter(DragEvent.DRAG_EXITED, event -> marker.setVisible(false));
        tabs.addEventFilter(DragEvent.DRAG_DROPPED, event -> {
            marker.setVisible(false);
            if (isOurs(event) && isOverTabBar(tabs, event)) {
                workspace.move(dragged, window, dropIndex(tabs, event.getSceneX()));
                event.setDropCompleted(true);
                event.consume();
            }
        });
    }

    /** A bar in the gap between the tabs where the tab would land. */
    private static void showMarker(Region marker, TabPane tabs, double sceneX) {
        List<Bounds> tabBounds = tabBounds(tabs);
        Node tabBar = tabs.lookup(".tab-header-area");
        if (tabBar == null) {
            return;
        }
        Bounds bar = tabBar.localToScene(tabBar.getBoundsInLocal());
        int index = dropIndex(tabs, sceneX);
        double gapX = tabBounds.isEmpty() ? bar.getMinX()
                : index == 0 ? tabBounds.get(0).getMinX()
                : tabBounds.get(index - 1).getMaxX();
        Point2D topLeft = marker.getParent().sceneToLocal(gapX - MARKER_WIDTH / 2, bar.getMinY());
        marker.resizeRelocate(topLeft.getX(), topLeft.getY(), MARKER_WIDTH, bar.getHeight());
        marker.setVisible(true);
    }

    private static boolean isOurs(DragEvent event) {
        return dragged != null && event.getDragboard().hasContent(TAB);
    }

    /** Over the row of tabs; an empty window takes a tab anywhere. */
    private static boolean isOverTabBar(TabPane tabs, DragEvent event) {
        Node tabBar = tabs.lookup(".tab-header-area");
        if (tabs.getTabs().isEmpty() || tabBar == null) {
            return true;
        }
        return tabBar.localToScene(tabBar.getBoundsInLocal()).contains(event.getSceneX(), event.getSceneY());
    }

    /** The number of tabs whose middle is left of the drop point. */
    private static int dropIndex(TabPane tabs, double sceneX) {
        return (int) tabBounds(tabs).stream().filter(bounds -> bounds.getCenterX() < sceneX).count();
    }

    /** Where the tabs are in the scene, from left to right. */
    private static List<Bounds> tabBounds(TabPane tabs) {
        return tabs.lookupAll(".tab-header-area .tab").stream()
                .map(tab -> tab.localToScene(tab.getBoundsInLocal()))
                .sorted(Comparator.comparingDouble(Bounds::getMinX))
                .toList();
    }
}
