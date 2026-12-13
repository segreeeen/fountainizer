package at.felixb.fountainizer.ui.editorui.common;

import at.felixb.fountainizer.ui.editorui.dock.DockArea;
import at.felixb.fountainizer.ui.editorui.dock.TabDragging;
import javafx.scene.Node;
import javafx.scene.SnapshotParameters;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.DataFormat;
import javafx.scene.input.Dragboard;
import javafx.scene.input.TransferMode;
import javafx.scene.paint.Color;

/** Starts moving something by drag and drop: a tab ({@link TabDragging}) or a pane ({@link DockArea}). */
public final class DragStart {

    private DragStart() {
    }

    /**
     * Starts a drag from {@code handle}, carrying {@code value} as {@code format}; the mouse shows a picture of the
     * handle meanwhile.
     */
    public static void from(Node handle, DataFormat format, String value) {
        Dragboard dragboard = handle.startDragAndDrop(TransferMode.MOVE);
        ClipboardContent content = new ClipboardContent();
        content.put(format, value);
        dragboard.setContent(content);
        SnapshotParameters parameters = new SnapshotParameters();
        parameters.setFill(Color.TRANSPARENT);
        dragboard.setDragView(handle.snapshot(parameters, null));
    }
}
