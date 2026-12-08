package at.hsol.fountainizer.ui.editorui;

import javafx.beans.value.ChangeListener;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;

/**
 * The view "Szenen" of the script details (spec, 4.25): the scenes of the script in front, numbered, with their
 * heading and line, one line each. Choosing a scene puts the cursor at the start of its heading ({@link DetailsList}).
 * It does not follow the cursor. The list follows the text: it changes whenever the script has been parsed.
 */
final class ScenesView {

    private final DetailsList<ScriptOutline.Scene> list = new DetailsList<>("scenes-list",
            Messages.get("scenes.none"), SceneEntry::new, this::goTo,
            (scene, query) -> DetailsList.numbered(scene.number(), scene.heading(), query));
    private final ChangeListener<ScriptOutline> outlineChanged =
            (observable, old, outline) -> list.show(outline.scenes());
    private ScriptDocument document;

    Node node() {
        return list.node();
    }

    /** Shows the scenes of {@code shown}, the script in front, and follows them; none without a script. */
    void follow(ScriptDocument shown) {
        if (document != null) {
            document.outlineProperty().removeListener(outlineChanged);
        }
        document = shown;
        if (document != null) {
            document.outlineProperty().addListener(outlineChanged);
            list.show(document.outlineProperty().get().scenes());
        } else {
            list.show(ScriptOutline.EMPTY.scenes());
        }
    }

    private void goTo(ScriptOutline.Scene scene) {
        if (document != null) {
            document.goTo(scene.line(), 0);
        }
    }

    /** Number, heading (with "…" when too long; whole in the tooltip), line. */
    private static final class SceneEntry implements DetailsList.Entry<ScriptOutline.Scene> {

        private final Label number = new Label();
        private final Label heading = new Label();
        private final Label line = new Label();
        private final Tooltip tooltip = new Tooltip();
        private final HBox box;

        SceneEntry() {
            number.getStyleClass().add("details-number");
            number.setMinWidth(Label.USE_PREF_SIZE);
            heading.getStyleClass().add("scene-heading");
            heading.setMinWidth(0);
            heading.setMaxWidth(Double.MAX_VALUE);
            heading.setTooltip(tooltip);
            HBox.setHgrow(heading, Priority.ALWAYS);
            line.getStyleClass().add("details-line");
            line.setMinWidth(Label.USE_PREF_SIZE);
            box = new HBox(number, heading, line);
            box.setAlignment(Pos.BASELINE_LEFT);
            box.getStyleClass().add("scene-entry");
        }

        @Override
        public Node node() {
            return box;
        }

        @Override
        public void show(ScriptOutline.Scene scene, int index) {
            number.setText(Integer.toString(scene.number()));
            heading.setText(scene.heading());
            tooltip.setText(scene.heading());
            line.setText(Messages.get("details.line", scene.line() + 1)); // as the line numbers of the editor
        }
    }
}
