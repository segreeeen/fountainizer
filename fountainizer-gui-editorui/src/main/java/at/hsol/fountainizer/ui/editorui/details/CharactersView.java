package at.hsol.fountainizer.ui.editorui.details;

import at.hsol.fountainizer.core.api.types.CharacterDetails;
import at.hsol.fountainizer.core.api.types.CharacterDetailsBlock;
import at.hsol.fountainizer.ui.editorui.common.DialogParts;
import at.hsol.fountainizer.ui.editorui.common.Icon;
import at.hsol.fountainizer.ui.editorui.common.MessageKey;
import at.hsol.fountainizer.ui.editorui.common.Messages;
import at.hsol.fountainizer.ui.editorui.common.Question;
import at.hsol.fountainizer.ui.editorui.details.DetailsList;
import at.hsol.fountainizer.ui.editorui.details.OpenEntries;
import at.hsol.fountainizer.ui.editorui.script.ScriptDocument;
import at.hsol.fountainizer.ui.editorui.text.CharacterRenaming;
import at.hsol.fountainizer.ui.editorui.text.CharacterTypos;
import at.hsol.fountainizer.ui.editorui.text.ScriptOutline;
import at.hsol.fountainizer.ui.editorui.theme.Theme;
import javafx.beans.value.ChangeListener;
import javafx.collections.ListChangeListener;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputControl;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The view "Figuren" of the script details (spec, 4.26): the characters of the script in front, as the character
 * page prints them (name, takes, first and last take), sorted by takes or by name. Clicking a character goes through
 * its takes: to the first, and on each further click to the next ({@link #nextTake}). The list follows the text: it
 * changes whenever the script has been parsed.
 * <p>
 * The arrow before a character opens it (spec, 4.35): fields for its name, gender, traits and background. A new name
 * renames it in the character lines of the script. Ctrl+click chooses several characters; "Zusammenführen…" merges
 * them into one of them (4.36). A character whose name is probably a typo of a more frequent one says so, with
 * actions to merge it into that one or to leave it (4.44).
 */
public final class CharactersView implements DetailsContent {

    /** The genders to choose, as they are kept in the script (6.11); shown in the language of the editor. */
    /** How many lines the field for the background shows before it scrolls. */
    private static final int BACKGROUND_ROWS = 4;
    private static final List<Gender> GENDERS = List.of(
            new Gender(CharacterDetails.MALE, MessageKey.CHARACTERS_GENDER_MALE),
            new Gender(CharacterDetails.FEMALE, MessageKey.CHARACTERS_GENDER_FEMALE),
            new Gender(CharacterDetails.DIVERSE, MessageKey.CHARACTERS_GENDER_DIVERSE),
            new Gender(CharacterDetails.UNKNOWN, MessageKey.CHARACTERS_GENDER_UNKNOWN));

    /** A gender to choose: as kept in the script, and its name in the editor. */
    private record Gender(String kept, MessageKey messageKey) {
        String shown() {
            return Messages.get(messageKey);
        }
    }

    private final DetailsList<ScriptOutline.Character> list = new DetailsList<>("characters-list",
            Messages.get(MessageKey.CHARACTERS_NONE), CharacterEntry::new, this::goToNextTake, this::matches);
    private final ToggleGroup sortGroup = new ToggleGroup();
    private final ToggleButton byTakes =
            sortButton(ScriptOutline.CharacterSort.TAKES, MessageKey.CHARACTERS_SORT_TAKES);
    private final ToggleButton byName = sortButton(ScriptOutline.CharacterSort.NAME, MessageKey.CHARACTERS_SORT_NAME);
    private final Button merge = new Button(Messages.get(MessageKey.CHARACTERS_MERGE));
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
    /** The characters opened, by their names (as {@link CharacterDetailsBlock#key}). */
    private final OpenEntries<String> open = new OpenEntries<>(list::refresh);
    /** The characters that are probably typos, by {@link ScriptOutline.Character#key()} (spec, 4.44). */
    private Map<String, CharacterTypos.Typo> typos = Map.of();

    /** Where in the takes of a character the cursor was put last. */
    private record Step(String key, int take) {
    }

    CharactersView() {
        byTakes.setSelected(true);
        list.chooseSeveral();
        list.identifiedBy(ScriptOutline.Character::key);
        merge.setFocusTraversable(false);
        merge.getStyleClass().add("characters-merge");
        merge.setOnAction(event -> askMerge());
        merge.setVisible(false);
        list.chosen().addListener((ListChangeListener<ScriptOutline.Character>) change ->
                merge.setVisible(list.chosen().size() >= 2));
        Region space = new Region();
        HBox.setHgrow(space, Priority.ALWAYS);
        HBox sortButtons = new HBox(byTakes, byName);
        sortButtons.getStyleClass().add("characters-sort");
        HBox top = new HBox(merge, space, sortButtons);
        top.setAlignment(Pos.CENTER_LEFT);
        top.getStyleClass().add("characters-top");
        node = new BorderPane(list.node(), top, null, null, null);
    }

    private ToggleButton sortButton(ScriptOutline.CharacterSort value, MessageKey key) {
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

    @Override
    public Node node() {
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
    @Override
    public void follow(ScriptDocument shown) {
        if (document != null) {
            document.outlineProperty().removeListener(outlineChanged);
        }
        if (shown != document) {
            open.closeAll(); // another script: its characters are closed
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
        ScriptDocument shown = document;
        typos = shown == null ? Map.of() : CharacterTypos.find(characters, shown::characterDetails);
        list.show(characters.stream().sorted(sort.comparator()).toList());
    }

    /** By name, and by the traits noted (spec, 4.35). */
    private boolean matches(ScriptOutline.Character character, String query) {
        return DetailsList.contains(character.name(), query)
                || document != null && DetailsList.contains(document.characterDetails(character.name()).traits(),
                query);
    }

    /** Chooses the entry of the character with that key and scrolls to it (spec, 4.28). */
    void select(String key) {
        list.select(character -> character.key().equals(key));
    }

    /** Chooses the character with that key, opens it and scrolls to it (spec, 4.37). */
    void selectAndOpen(String key) {
        if (document != null) {
            document.outlineProperty().get().characters().stream().filter(c -> c.key().equals(key)).findFirst()
                    .ifPresent(character -> open.open(CharacterDetailsBlock.key(character.name())));
        }
        select(key);
        list.refresh();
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
        String count = Messages.get(MessageKey.CHARACTERS_TAKES, character.takes());
        if (character.firstTake() == 0) {
            return count;
        }
        String range = character.firstTake() == character.lastTake() ? Integer.toString(character.firstTake())
                : character.firstTake() + "–" + character.lastTake();
        return count + " · " + range;
    }

    /** A gender as kept in the script, as the editor shows it: "male" is "männlich"; own words as they are. */
    public static String shownGender(String kept) {
        return GENDERS.stream().filter(gender -> gender.kept().equals(kept)).findFirst().map(Gender::shown)
                .orElse(kept);
    }

    /** A gender as chosen or typed, as kept in the script: "männlich" is "male"; own words as they are. */
    public static String keptGender(String shown) {
        String typed = shown == null ? "" : shown.strip();
        return GENDERS.stream()
                .filter(gender -> typed.equalsIgnoreCase(gender.shown()) || typed.equalsIgnoreCase(gender.kept()))
                .map(Gender::kept)
                .findFirst().orElse(typed);
    }

    /**
     * A new name for {@code character} (spec, 4.35): in capitals, in its character lines. Empty: not taken. The
     * name of another character: merged into it, if the user agrees. Gives whether the name was taken.
     */
    private boolean rename(ScriptOutline.Character character, String typed) {
        String name = CharacterRenaming.cleaned(typed);
        if (document == null || name.isEmpty() || name.equals(character.name())) {
            return false;
        }
        return document.outlineProperty().get().characters().stream()
                .filter(c -> c != character
                        && CharacterDetailsBlock.key(c.name()).equals(CharacterDetailsBlock.key(name)))
                .findFirst()
                .map(other -> {
                    boolean merging = askMergeInto(other);
                    if (merging) {
                        merge(List.of(character), other);
                    }
                    return merging;
                })
                .orElseGet(() -> {
                    open.rename(CharacterDetailsBlock.key(character.name()), CharacterDetailsBlock.key(name));
                    document.renameCharacters(List.of(character.name()), name);
                    return true;
                });
    }

    /** "EDWARD gibt es schon. Zusammenführen?" */
    private boolean askMergeInto(ScriptOutline.Character existing) {
        return Question.of(node.getScene().getWindow(),
                        Messages.get(MessageKey.CHARACTERS_RENAME_EXISTS, existing.name()),
                        Messages.get(MessageKey.CHARACTERS_RENAME_EXISTS_TEXT))
                .titled(Messages.get(MessageKey.CHARACTERS_MERGE_TITLE))
                .yes(Messages.get(MessageKey.CHARACTERS_MERGE_DO))
                .ask();
    }

    /** "Zu welcher Figur zusammenführen?" for the characters chosen (spec, 4.36). */
    private void askMerge() {
        List<ScriptOutline.Character> chosen = List.copyOf(list.chosen());
        if (document == null || chosen.size() < 2) {
            return;
        }
        ToggleGroup targets = new ToggleGroup();
        VBox choices = new VBox(DialogParts.SMALL_GAP);
        ScriptOutline.Character most = chosen.stream()
                .max(Comparator.comparingInt(ScriptOutline.Character::takes)).orElseThrow();
        Map<RadioButton, ScriptOutline.Character> byButton = new LinkedHashMap<>();
        chosen.forEach(character -> {
            RadioButton button = new RadioButton(character.name() + "  (" + takes(character) + ")");
            button.setToggleGroup(targets);
            button.setSelected(character == most);
            byButton.put(button, character);
            choices.getChildren().add(button);
        });
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.initOwner(node.getScene().getWindow());
        dialog.setTitle(Messages.get(MessageKey.CHARACTERS_MERGE_TITLE));
        dialog.setHeaderText(Messages.get(MessageKey.CHARACTERS_MERGE_QUESTION));
        ButtonType doMerge = new ButtonType(Messages.get(MessageKey.CHARACTERS_MERGE_DO), ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().setAll(doMerge, ButtonType.CANCEL);
        dialog.getDialogPane().setContent(choices);
        Theme.openAtContentSize(dialog);
        if (dialog.showAndWait().filter(doMerge::equals).isEmpty()) {
            return;
        }
        ScriptOutline.Character target = byButton.get((RadioButton) targets.getSelectedToggle());
        merge(chosen.stream().filter(character -> character != target).toList(), target);
    }

    /** The character lines of {@code others} get the name of {@code target}; their details go into its (4.36). */
    private void merge(List<ScriptOutline.Character> others, ScriptOutline.Character target) {
        others.forEach(other -> open.close(CharacterDetailsBlock.key(other.name())));
        document.renameCharacters(others.stream().map(ScriptOutline.Character::name).toList(), target.name());
        select(target.key());
    }

    /** Selects {@code character} and goes to its first take, as a click on its entry does (spec, 4.44). */
    private void goToFirstTake(ScriptOutline.Character character) {
        if (document == null || character.takeLines().isEmpty()) {
            return;
        }
        select(character.key());
        stepping = new Step(character.key(), 0);
        list.refresh();
        document.goTo(character.takeLines().get(0), 0);
    }

    /** {@code character} is not a typo of {@code other}: noted with it, the hint goes (spec, 4.44, 6.12). */
    private void ignoreTypo(ScriptOutline.Character character, ScriptOutline.Character other) {
        CharacterDetails details = document.characterDetails(character.name());
        List<String> names = new ArrayList<>(details.notTypoOf());
        names.add(other.name());
        document.noteCharacterDetails(details.withNotTypoOf(names));
        showCharacters(); // the outline stays the same: the hints are found again here
    }

    /** The names typed into "Kein Tippfehler von", separated by commas. */
    public static List<String> typedNames(String typed) {
        return Arrays.stream(typed.split(",")).map(String::strip).filter(name -> !name.isEmpty()).toList();
    }

    /**
     * Arrow, name and takes; below, while going through its takes, which one it is at; when open, the fields of the
     * character (spec, 4.35).
     */
    private final class CharacterEntry implements DetailsList.Entry<ScriptOutline.Character> {

        private final Label arrow = open.arrow("character-arrow",
                () -> Optional.ofNullable(this.character).map(shown -> CharacterDetailsBlock.key(shown.name())));
        private final Label name = new Label();
        private final Label takes = new Label();
        private final Label step = new Label();
        private final TextField nameField = new TextField();
        private final ComboBox<String> genderField = new ComboBox<>();
        private final TextField traitsField = new TextField();
        private final TextArea backgroundField = new TextArea();
        private final Label notTypoOfLabel = new Label(Messages.get(MessageKey.CHARACTERS_FIELD_NOT_TYPO_OF));
        private final TextField notTypoOfField = new TextField();
        private final Text typoBefore = new Text();
        private final Hyperlink typoName = new Hyperlink();
        private final Text typoAfter = new Text();
        private final Button typoMerge = new Button();
        private final Button typoIgnore = new Button();
        private final HBox typo;
        private CharacterTypos.Typo shownTypo;
        private final GridPane form = new GridPane();
        private final VBox box;
        private ScriptOutline.Character character;

        CharacterEntry() {
            name.getStyleClass().add("character-name");
            name.setMinWidth(0);
            takes.getStyleClass().add("details-line");
            takes.setMinWidth(Label.USE_PREF_SIZE);
            step.getStyleClass().add("character-step");
            Region space = new Region();
            HBox.setHgrow(space, Priority.ALWAYS);
            HBox top = new HBox(arrow, name, space, takes);
            top.setAlignment(Pos.BASELINE_LEFT);
            typo = buildTypo();
            buildForm();
            box = new VBox(top);
            box.getStyleClass().add("character-entry");
        }

        /** "Ähnlichkeit zu EDWARD gefunden. Zusammenführen?" with the actions merge and leave it (spec, 4.44). */
        private HBox buildTypo() {
            typoBefore.getStyleClass().add("character-typo-text");
            typoAfter.getStyleClass().add("character-typo-text");
            typoName.setOnAction(event -> {
                if (shownTypo != null) {
                    goToFirstTake(shownTypo.of());
                }
            });
            TextFlow sentence = new TextFlow(typoBefore, typoName, typoAfter);
            sentence.setMinWidth(0);
            HBox.setHgrow(sentence, Priority.SOMETIMES);
            typoMerge.setGraphic(Icon.MERGE.node());
            typoMerge.setOnAction(event -> {
                if (document != null && character != null && shownTypo != null) {
                    merge(List.of(character), shownTypo.of());
                }
            });
            typoIgnore.setGraphic(Icon.CROSS.node());
            typoIgnore.setTooltip(new Tooltip(Messages.get(MessageKey.CHARACTERS_TYPO_IGNORE)));
            typoIgnore.setOnAction(event -> {
                if (document != null && character != null && shownTypo != null) {
                    ignoreTypo(character, shownTypo.of());
                }
            });
            HBox hint = new HBox(sentence, typoMerge, typoIgnore);
            hint.setAlignment(Pos.CENTER_LEFT);
            hint.getStyleClass().addAll(DetailsList.FORM, "character-typo");
            // clicks on the hint neither go to the character nor choose it
            hint.setOnMouseClicked(event -> event.consume());
            return hint;
        }

        private void buildForm() {
            genderField.setEditable(true);
            GENDERS.forEach(gender -> genderField.getItems().add(gender.shown()));
            genderField.setMaxWidth(Double.MAX_VALUE);
            backgroundField.setWrapText(true);
            backgroundField.setPrefRowCount(BACKGROUND_ROWS);
            form.getStyleClass().add(DetailsList.FORM);
            form.getStyleClass().add("character-form");
            form.setHgap(DialogParts.GAP);
            form.setVgap(DialogParts.SMALL_GAP);
            ColumnConstraints labels = new ColumnConstraints();
            labels.setMinWidth(Region.USE_PREF_SIZE);
            ColumnConstraints fields = new ColumnConstraints();
            fields.setHgrow(Priority.ALWAYS);
            fields.setMinWidth(0);
            form.getColumnConstraints().setAll(labels, fields);
            form.addRow(0, formLabel(MessageKey.CHARACTERS_FIELD_NAME), nameField);
            form.addRow(1, formLabel(MessageKey.CHARACTERS_FIELD_GENDER), genderField);
            form.addRow(2, formLabel(MessageKey.CHARACTERS_FIELD_TRAITS), traitsField);
            form.add(formLabel(MessageKey.CHARACTERS_FIELD_BACKGROUND), 0, 3, 2, 1);
            form.add(backgroundField, 0, 4, 2, 1);
            form.addRow(5, notTypoOfLabel, notTypoOfField);
            // clicks into the fields neither go to the character nor choose it
            form.setOnMouseClicked(event -> event.consume());

            committedOnEnterOrLeave(nameField, () -> {
                if (character != null && !rename(character, nameField.getText())) {
                    nameField.setText(character.name());
                }
            }, () -> character == null ? "" : character.name());
            committedOnEnterOrLeave(notTypoOfField, () -> {
                note(details().withNotTypoOf(typedNames(notTypoOfField.getText())));
                showCharacters(); // a name taken out: the hint comes back
            }, () -> String.join(", ", details().notTypoOf()));
            committedOnEnterOrLeave(traitsField, () -> note(details().withTraits(traitsField.getText())),
                    () -> details().traits());
            committedOnEnterOrLeave(genderField.getEditor(),
                    () -> note(details().withGender(keptGender(genderField.getEditor().getText()))),
                    () -> shownGender(details().gender()));
            genderField.setOnAction(event -> {
                String chosen = genderField.getValue();
                if (chosen != null && character != null) {
                    note(details().withGender(keptGender(chosen)));
                }
            });
            // several lines: Enter is a new line; leaving the field takes it, Escape gives back what it was
            backgroundField.focusedProperty().addListener((observable, was, focused) -> {
                if (!focused && character != null) {
                    note(details().withBackground(backgroundField.getText()));
                }
            });
            backgroundField.setOnKeyPressed(event -> {
                if (event.getCode() == KeyCode.ESCAPE && character != null) {
                    backgroundField.setText(details().background());
                    event.consume();
                }
            });
        }

        /** Enter and leaving the field take what is typed ({@code commit}); Escape gives back {@code before}. */
        private void committedOnEnterOrLeave(TextInputControl field, Runnable commit,
                                             Supplier<String> before) {
            boolean[] committing = {false}; // a question while taking it moves the focus: no second commit
            Runnable once = () -> {
                if (!committing[0]) {
                    committing[0] = true;
                    try {
                        commit.run();
                    } finally {
                        committing[0] = false;
                    }
                }
            };
            field.setOnKeyPressed(event -> {
                if (event.getCode() == KeyCode.ENTER) {
                    once.run();
                    event.consume();
                } else if (event.getCode() == KeyCode.ESCAPE) {
                    field.setText(before.get());
                    event.consume();
                }
            });
            field.focusedProperty().addListener((observable, was, focused) -> {
                if (!focused && character != null && !field.getText().equals(before.get())) {
                    once.run();
                }
            });
        }

        private Label formLabel(MessageKey key) {
            Label label = new Label(Messages.get(key));
            label.getStyleClass().add("character-form-label");
            return label;
        }

        private CharacterDetails details() {
            return document.characterDetails(character.name());
        }

        private void note(CharacterDetails details) {
            if (document != null && character != null) {
                document.noteCharacterDetails(details);
            }
        }

        @Override
        public Node node() {
            return box;
        }

        @Override
        public void show(ScriptOutline.Character shown, int index) {
            boolean same = character != null && character.key().equals(shown.key());
            character = shown;
            name.setText(shown.name());
            takes.setText(CharactersView.takes(shown));
            boolean here = stepping != null && stepping.key().equals(shown.key());
            box.getChildren().removeAll(typo, step, form);
            shownTypo = typos.get(shown.key());
            if (shownTypo != null) {
                String[] sentence = Messages.get(MessageKey.CHARACTERS_TYPO, "\u0000").split("\u0000", 2);
                typoBefore.setText(sentence[0]);
                typoName.setText(shownTypo.of().name());
                typoAfter.setText(sentence.length > 1 ? sentence[1] : "");
                typoMerge.setTooltip(
                        new Tooltip(Messages.get(MessageKey.CHARACTERS_TYPO_MERGE, shownTypo.of().name())));
                box.getChildren().add(typo);
            }
            if (here) {
                step.setText(Messages.get(MessageKey.CHARACTERS_STEP, stepping.take() + 1, shown.takeLines().size()));
                box.getChildren().add(step);
            }
            String key = CharacterDetailsBlock.key(shown.name());
            open.show(arrow, key);
            boolean opened = document != null && open.isOpen(key);
            if (opened) {
                // a field being typed in keeps what is typed, as long as it is the same character
                CharacterDetails details = details();
                fill(nameField, shown.name(), same);
                fill(genderField.getEditor(), shownGender(details.gender()), same);
                fill(traitsField, details.traits(), same);
                fill(backgroundField, details.background(), same);
                fill(notTypoOfField, String.join(", ", details.notTypoOf()), same);
                boolean anyIgnored = !details.notTypoOf().isEmpty() || same && notTypoOfField.isFocused();
                notTypoOfLabel.setVisible(anyIgnored);
                notTypoOfLabel.setManaged(anyIgnored);
                notTypoOfField.setVisible(anyIgnored);
                notTypoOfField.setManaged(anyIgnored);
                box.getChildren().add(form);
            }
        }

        private static void fill(TextInputControl field, String text, boolean same) {
            if (!(same && field.isFocused())) {
                field.setText(text);
            }
        }
    }
}
