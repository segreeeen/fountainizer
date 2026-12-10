package at.hsol.fountainizer.ui.editorui.details;

import javafx.scene.Node;

import java.util.Objects;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * A view of the script details (spec, 4.20), such as the scenes, kept in a register of the application. Every window
 * has its own script details, so each makes its own content of the view.
 *
 * @param id   as in the layout ({@code DockLayout.Placement#view()}); unique among the views
 * @param name on its tab and in the header of the pane
 * @param icon makes its symbol, for its tab
 * @param make makes its content for the script details of one window
 */
public record DetailsView(String id, String name, Supplier<Node> icon,
                          Function<ScriptDetailsPane, DetailsContent> make) {

    public DetailsView {
        Objects.requireNonNull(id);
        Objects.requireNonNull(name);
        Objects.requireNonNull(icon);
        Objects.requireNonNull(make);
    }
}
