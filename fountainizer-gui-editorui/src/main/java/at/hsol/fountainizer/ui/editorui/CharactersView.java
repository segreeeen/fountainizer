package at.hsol.fountainizer.ui.editorui;

import javafx.beans.value.ChangeListener;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.function.Consumer;

/**
 * The view "Figuren" of the script details (spec, 4.26): the characters of the script in front, as the character
 * page prints them (name, takes, first and last take), sorted by takes or by name. Clicking a character goes through
 * its takes: to the first, and on each further click to the next ({@link #nextTake}). The list follows the text: it
 * changes whenever the script has been parsed.
 */
final class CharactersView {

    private final DetailsList<ScriptOutline.Character> list = new DetailsList<>("characters-list",
            Messages.get("characters.none"), CharacterEntry::new, this::goToNextTake,
            (character, query) -> DetailsList.contains(character.name(), query));
    private final ToggleGroup sortGroup = new ToggleGroup();
    private final ToggleButton byTakes = sortButton(ScriptOutline.CharacterSort.TAKES, "characters.sort.takes");
    private final ToggleButton byName = sortButton(ScriptOutline.CharacterSort.NAME, "characters.sort.name");
    private final BorderPane node;
    private final ChangeListener<ScriptOutline> outlineChanged = (observable, old, outline) -> {
        stepping = null; // written on: the place in the takes is gone
        showCharacters();
    };
    private ScriptDocument document;
    private ScriptOutline.CharacterSort sort = ScriptOutline.CharacterSort.TAKES;
    private Consumer<ScriptOutline.CharacterSort> sortChosen = chosen -> { };
    /** The character whose takes were gone through last, and which of them it is at; null for none. */
    private Step stepping;

    /** Where in the takes of a character the cursor was put last. */
    private record Step(String key, int take) {
    }

    CharactersView() {
        byTakes.setSelected(true);
        HBox sortBar = new HBox(byTakes, byName);
        sortBar.getStyleClass().add("characters-sort");
        sortBar.setAlignment(Pos.CENTER_RIGHT);
        node = new BorderPane(list.node(), sortBar, null, null, null);
    }

    private ToggleButton sortButton(ScriptOutline.CharacterSort value, String key) {
        ToggleButton button = new ToggleButton(Messages.get(key));
        button.setToggleGroup(sortGroup);
        button.setFocusTraversable(false);
        button.setOnAction(event -> {
            button.setSelected(true); // one of the two is always chosen
            if (sort != value) {
                sort(value);
                sortChosen.accept(value);
            }
        });
        return button;
    }

    Node node() {
        return node;
    }

    /** Sorts the characters so; {@code chosen} gets the order the user chooses, to keep it (spec, 4.26). */
    void sorting(ScriptOutline.CharacterSort value, Consumer<ScriptOutline.CharacterSort> chosen) {
        sortChosen = chosen;
        sort(value);
    }

    private void sort(ScriptOutline.CharacterSort value) {
        if (sort != value) {
            sort = value;
            showCharacters();
        }
        (value == ScriptOutline.CharacterSort.NAME ? byName : byTakes).setSelected(true);
    }

    /** Shows the characters of {@code shown}, the script in front, and follows them; none without a script. */
    void follow(ScriptDocument shown) {
        if (document != null) {
            document.outlineProperty().removeListener(outlineChanged);
        }
        document = shown;
        stepping = null;
        if (document != null) {
            document.outlineProperty().addListener(outlineChanged);
        }
        showCharacters();
    }

    private void showCharacters() {
        List<ScriptOutline.Character> characters = document == null ? List.of()
                : document.outlineProperty().get().characters();
        list.show(characters.stream().sorted(sort.comparator()).toList());
    }

    /** Chooses the entry of the character with that key and scrolls to it (spec, 4.28). */
    void select(String key) {
        list.select(character -> character.key().equals(key));
    }

    private void goToNextTake(ScriptOutline.Character character) {
        if (document == null || character.takeLines().isEmpty()) {
            return;
        }
        int take = nextTake(character.takeLines(), document.cursorLine());
        stepping = new Step(character.key(), take);
        list.refresh();
        document.goTo(character.takeLines().get(take), 0);
    }

    /**
     * Which take to go to, from 0: the one after the take the cursor is on ({@code cursorLine}), the first after the
     * last; the first when the cursor is not on a take of this character.
     */
    static int nextTake(List<Integer> takeLines, int cursorLine) {
        int at = takeLines.indexOf(cursorLine);
        return at < 0 ? 0 : (at + 1) % takeLines.size();
    }

    /** The takes of {@code character} as the entry shows them: "84 Takes · 1–312". */
    static String takes(ScriptOutline.Character character) {
        String count = Messages.get("characters.takes", character.takes());
        if (character.firstTake() == 0) {
            return count;
        }
        String range = character.firstTake() == character.lastTake() ? Integer.toString(character.firstTake())
                : character.firstTake() + "–" + character.lastTake();
        return count + " · " + range;
    }

    /** Name and takes; below, while going through its takes, which one it is at. */
    private final class CharacterEntry implements DetailsList.Entry<ScriptOutline.Character> {

        private final Label name = new Label();
        private final Label takes = new Label();
        private final Label step = new Label();
        private final VBox box;

        CharacterEntry() {
            name.getStyleClass().add("character-name");
            name.setMinWidth(0);
            takes.getStyleClass().add("details-line");
            takes.setMinWidth(Label.USE_PREF_SIZE);
            step.getStyleClass().add("character-step");
            Region space = new Region();
            HBox.setHgrow(space, Priority.ALWAYS);
            HBox top = new HBox(name, space, takes);
            top.setAlignment(Pos.BASELINE_LEFT);
            box = new VBox(top);
            box.getStyleClass().add("character-entry");
        }

        @Override
        public Node node() {
            return box;
        }

        @Override
        public void show(ScriptOutline.Character character, int index) {
            name.setText(character.name());
            takes.setText(CharactersView.takes(character));
            boolean here = stepping != null && stepping.key().equals(character.key());
            if (here) {
                step.setText(Messages.get("characters.step", stepping.take() + 1, character.takeLines().size()));
                if (!box.getChildren().contains(step)) {
                    box.getChildren().add(step);
                }
            } else {
                box.getChildren().remove(step);
            }
        }
    }
}
