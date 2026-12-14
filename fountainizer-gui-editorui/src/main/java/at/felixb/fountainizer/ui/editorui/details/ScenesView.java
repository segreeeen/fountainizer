package at.felixb.fountainizer.ui.editorui.details;

import at.felixb.fountainizer.ui.editorui.common.MessageKey;
import at.felixb.fountainizer.ui.editorui.common.Messages;
import at.felixb.fountainizer.ui.editorui.details.DetailsList;
import at.felixb.fountainizer.ui.editorui.details.OpenEntries;
import at.felixb.fountainizer.ui.editorui.script.ScriptDocument;
import at.felixb.fountainizer.ui.editorui.text.ScriptOutline;
import javafx.beans.value.ChangeListener;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * The view "Szenen" of the script details: the scenes of the script in front, numbered, with their
 * heading and line, one line each. Choosing a scene puts the cursor at the start of its heading ({@link DetailsList}).
 * The arrow before a scene opens it: below, who speaks in it, with their takes there; a click on one of them shows
 * it in the view "Figuren" ({@link #onCharacter}). It does not follow the cursor.
 * The list follows the text: it changes whenever the script has been parsed.
 */
public final class ScenesView implements DetailsContent {

    private final DetailsList<ScriptOutline.Scene> list = new DetailsList<>("scenes-list",
            Messages.get(MessageKey.SCENES_NONE), SceneEntry::new, this::goTo,
            (scene, query) -> scene.sceneNumber().equalsIgnoreCase(query.strip())
                    || DetailsList.contains(scene.heading(), query)
                    || scene.characters().stream().anyMatch(c -> DetailsList.contains(c.name(), query)));
    /** The scenes opened, by their numbers. */
    private final OpenEntries<Integer> open = new OpenEntries<>(list::refresh);
    private Consumer<String> characterChosen = key -> { };
    private final ChangeListener<ScriptOutline> outlineChanged =
            (observable, old, outline) -> list.show(outline.scenes());
    private ScriptDocument document;

    @Override
    public Node node() {
        return list.node();
    }

    /** Shows the scenes of {@code shown}, the script in front, and follows them; none without a script. */
    @Override
    public void follow(ScriptDocument shown) {
        if (document != null) {
            document.outlineProperty().removeListener(outlineChanged);
        }
        if (document != shown) {
            open.closeAll(); // another script: its scenes are closed
        }
        document = shown;
        if (document != null) {
            document.outlineProperty().addListener(outlineChanged);
            list.show(document.outlineProperty().get().scenes());
        } else {
            list.show(ScriptOutline.EMPTY.scenes());
        }
    }

    /** Chooses the scene with that number, opens it and scrolls to it. */
    void selectAndOpen(int number) {
        open.open(number);
        list.select(scene -> scene.number() == number);
        list.refresh();
    }

    private void goTo(ScriptOutline.Scene scene) {
        if (document != null) {
            document.goTo(scene.line(), 0);
        }
    }

    /** Who speaks in a scene: "EDWARD (3), WILL (1)". */
    public static String speakers(ScriptOutline.Scene scene) {
        if (scene.characters().isEmpty()) {
            return Messages.get(MessageKey.SCENES_NOBODY);
        }
        return scene.characters().stream().map(ScenesView::speaker).collect(Collectors.joining(", "));
    }

    private static String speaker(ScriptOutline.SceneCharacter character) {
        return character.name() + " (" + character.takes() + ")";
    }

    /** {@code chosen} gets the key of a character clicked in an open scene. */
    void onCharacter(Consumer<String> chosen) {
        characterChosen = chosen;
    }

    /** Arrow, number, heading (with "…" when too long; whole in the tooltip), line; when open, who speaks below. */
    private final class SceneEntry implements DetailsList.Entry<ScriptOutline.Scene> {

        private final Label arrow = open.arrow("scene-arrow",
                () -> Optional.ofNullable(this.scene).map(ScriptOutline.Scene::number));
        private final FlowPane speakers = new FlowPane();
        private final VBox entry;
        private ScriptOutline.Scene scene;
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
            box = new HBox(arrow, number, heading, line);
            box.setAlignment(Pos.BASELINE_LEFT);
            box.getStyleClass().add("scene-entry");
            speakers.getStyleClass().add("scene-speakers");
            speakers.setMinHeight(Region.USE_PREF_SIZE);
            speakers.setMinWidth(0); // never wider than the entry: the names wrap
            speakers.setPrefWidth(0);
            speakers.setPrefWrapLength(0);
            entry = new VBox(box);
            entry.setMinWidth(0);
        }

        @Override
        public Node node() {
            return entry;
        }

        /** One link per character, a comma after all but the last. */
        private void showSpeakers(ScriptOutline.Scene scene) {
            speakers.getChildren().clear();
            if (scene.characters().isEmpty()) {
                speakers.getChildren().add(new Label(Messages.get(MessageKey.SCENES_NOBODY)));
                return;
            }
            scene.characters().forEach(character -> {
                boolean last = character == scene.characters().getLast();
                Label link = new Label(speaker(character) + (last ? "" : ","));
                link.getStyleClass().add("scene-speaker");
                link.setOnMouseClicked(event -> {
                    if (event.getButton() == MouseButton.PRIMARY) {
                        characterChosen.accept(character.key());
                    }
                    event.consume(); // not to the heading of the scene
                });
                speakers.getChildren().add(link);
            });
        }

        @Override
        public void show(ScriptOutline.Scene scene, int index) {
            this.scene = scene;
            open.show(arrow, scene.number());
            if (open.isOpen(scene.number())) {
                showSpeakers(scene);
                if (!entry.getChildren().contains(speakers)) {
                    entry.getChildren().add(speakers);
                }
            } else {
                entry.getChildren().remove(speakers);
            }
            number.setText(scene.sceneNumber());
            heading.setText(scene.heading());
            tooltip.setText(scene.heading());
            line.setText(Messages.get(MessageKey.DETAILS_LINE, scene.line() + 1)); // as the line numbers of the editor
        }
    }
}
