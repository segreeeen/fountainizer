package at.hsol.fountainizer.ui.editorui.editor;

import at.hsol.fountainizer.plugin.internal.Scope;
import at.hsol.fountainizer.ui.editorui.common.MessageKey;
import at.hsol.fountainizer.ui.editorui.common.Messages;
import at.hsol.fountainizer.ui.editorui.extension.Register;
import javafx.beans.InvalidationListener;
import javafx.beans.WeakInvalidationListener;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;

/**
 * The small bar under an editor (spec, 4.33): where the cursor is (line and column) at the left, the
 * {@link StatusItem elements} of a register at the right, at first the zoom of all editors (4.21).
 */
public final class EditorStatusBar {

    /** The position and the space after it; the elements follow. */
    private static final int FIXED_CHILDREN = 2;

    private final Label position = new Label();
    private final HBox node;
    private final Register<StatusItem> items;
    private final Scope scope;
    /** Held here: the register knows it only weakly, so a closed tab can go. */
    private final InvalidationListener itemsChanged = observable -> showItems();

    /** @param scope where the values of plugins are shown: the scope of the script of the editor */
    public EditorStatusBar(Register<StatusItem> items, Scope scope) {
        this.items = items;
        this.scope = scope;
        position.getStyleClass().add("status-position");
        Region space = new Region();
        HBox.setHgrow(space, Priority.ALWAYS);
        node = new HBox(position, space);
        node.setAlignment(Pos.CENTER_LEFT);
        node.getStyleClass().add("editor-status-bar");
        showItems();
        items.revisionProperty().addListener(new WeakInvalidationListener(itemsChanged));
    }

    public Node node() {
        return node;
    }

    /** Shows where the cursor is; {@code line} and {@code column} from 0, shown from 1 as the line numbers. */
    public void showPosition(int line, int column) {
        position.setText(Messages.get(MessageKey.STATUS_POSITION, line + 1, column + 1));
    }

    /** Makes the nodes of the elements for this bar, again whenever the register changes. */
    private void showItems() {
        node.getChildren().remove(FIXED_CHILDREN, node.getChildren().size());
        node.getChildren().addAll(items.items().stream().map(item -> item.make().apply(scope)).toList());
    }
}
