package at.hsol.fountainizer.ui.editorui.editor;

import at.hsol.fountainizer.plugin.internal.Scope;
import javafx.scene.Node;

import java.util.Objects;
import java.util.function.Function;

/**
 * An element at the right of the bar under the editor (spec, 4.33), such as the zoom, kept in a register of the
 * application. Every editor has a bar of its own, so each bar makes its own node.
 *
 * @param id   who it is, unique among the elements
 * @param make makes the node for one bar, given the scope of its script, where the values of plugins are shown
 */
public record StatusItem(String id, Function<Scope, Node> make) {

    public StatusItem {
        Objects.requireNonNull(id);
        Objects.requireNonNull(make);
    }
}
