package at.hsol.fountainizer.ui.editorui.editor;

import javafx.scene.Node;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * An element at the right of the bar under the editor (spec, 4.33), such as the zoom, kept in a register of the
 * application. Every editor has a bar of its own, so each bar makes its own node.
 *
 * @param id   who it is, unique among the elements
 * @param make makes the node for one bar
 */
public record StatusItem(String id, Supplier<Node> make) {

    public StatusItem {
        Objects.requireNonNull(id);
        Objects.requireNonNull(make);
    }
}
