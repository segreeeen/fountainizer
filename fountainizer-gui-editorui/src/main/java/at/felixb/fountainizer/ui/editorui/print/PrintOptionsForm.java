package at.felixb.fountainizer.ui.editorui.print;

import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.core.api.types.TextEmphasis;
import at.felixb.fountainizer.ui.editorui.common.DialogParts;
import at.felixb.fountainizer.ui.editorui.common.MessageKey;
import at.felixb.fountainizer.ui.editorui.common.Messages;
import at.felixb.fountainizer.ui.editorui.print.CharacterDetailsChoice;
import at.felixb.fountainizer.ui.editorui.print.ScriptOptions;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static at.felixb.fountainizer.ui.editorui.common.DialogParts.GAP;

/**
 * How a script is printed: title page, character page (sorted, with which details), what is numbered, how the names
 * over dialogues are set apart, whether empty lines are joined, the characters marked. The fields of the dialog of
 * the export settings ({@link ExportOptionsDialog}).
 */
final class PrintOptionsForm {

    private static final double NOTE_WIDTH = 420;
    private static final int NUMBERS_PER_ROW = 4;

    private final CheckBox titlePage = new CheckBox(Messages.get(MessageKey.EXPORT_TITLE_PAGE));
    private final CheckBox characterPage = new CheckBox(Messages.get(MessageKey.EXPORT_CHARACTER_PAGE));
    private final RadioButton sortByName = new RadioButton(Messages.get(MessageKey.EXPORT_SORT_NAME));
    private final RadioButton sortByTakes = new RadioButton(Messages.get(MessageKey.EXPORT_SORT_TAKES));
    private final CharacterDetailsChoice characterDetails =
            new CharacterDetailsChoice(GAP, DialogParts.INDENT, characterPage.selectedProperty());
    private final CheckBox pageNumbers = new CheckBox(Messages.get(MessageKey.NUMBERING_PAGES));
    /** The kinds of lines numbered, {@link LineType#CHARACTER} for the takes. */
    private final Map<LineType, CheckBox> numbered = new LinkedHashMap<>();
    private final Map<TextEmphasis, CheckBox> nameStyle = new LinkedHashMap<>();
    private final CheckBox singleBlankLines = new CheckBox(Messages.get(MessageKey.EXPORT_SINGLE_BLANK_LINES));
    private final CharacterMarks marks;
    /** The options shown: what the form does not show of them stays. */
    private final ScriptOptions shown;

    /** The fields, set to {@code options}; {@code characters} are the ones of the script, that can be marked. */
    PrintOptionsForm(ScriptOptions options, List<String> characters) {
        this.shown = options;
        titlePage.setSelected(options.titlePage());
        characterPage.setSelected(options.characterPage());
        ToggleGroup sort = new ToggleGroup();
        Stream.of(sortByName, sortByTakes).forEach(button -> {
            button.setToggleGroup(sort);
            button.disableProperty().bind(characterPage.selectedProperty().not());
        });
        sort.selectToggle(options.sort() == CharacterOrder.BY_TAKES ? sortByTakes : sortByName);
        characterDetails.select(options.characterDetails());
        pageNumbers.setSelected(options.pageNumbers());
        addBoxes(numbered, Numbering.KINDS, options.numbered());
        addBoxes(nameStyle, Numbering.NAME_STYLES, options.characterStyle());
        singleBlankLines.setSelected(options.singleBlankLines());
        singleBlankLines.setTooltip(new Tooltip(Messages.get(MessageKey.EXPORT_SINGLE_BLANK_LINES_TIP)));
        marks = new CharacterMarks(characters, options.marks(), options.scriptPerCharacter());
    }

    /** Puts a box into {@code boxes} for each of {@code labels}, in their order, checked if it is in {@code chosen}. */
    private static <T> void addBoxes(Map<T, CheckBox> boxes, Map<T, MessageKey> labels, Set<T> chosen) {
        labels.forEach((thing, key) -> {
            CheckBox box = new CheckBox(Messages.get(key));
            box.setSelected(chosen.contains(thing));
            boxes.put(thing, box);
        });
    }

    /** The things of {@code boxes} whose box is checked. */
    private static <T> Set<T> checked(Map<T, CheckBox> boxes) {
        return boxes.entrySet().stream().filter(entry -> entry.getValue().isSelected()).map(Map.Entry::getKey)
                .collect(Collectors.toSet());
    }

    /**
     * Puts the fields into {@code form}, in column 0 from row 0, in sections with a title: the pages printed, what is
     * numbered, how the script looks, the characters marked; gives the next free row.
     */
    int addTo(GridPane form) {
        HBox sort = DialogParts.indented(new HBox(GAP, new Label(Messages.get(MessageKey.EXPORT_SORT)), sortByName,
                sortByTakes));
        sort.setAlignment(Pos.CENTER_LEFT);

        GridPane numbers = new GridPane();
        numbers.setHgap(2 * GAP);
        numbers.setVgap(GAP);
        List<CheckBox> numberBoxes = new ArrayList<>();
        numberBoxes.add(pageNumbers);
        numberBoxes.addAll(numbered.values());
        for (int i = 0; i < numberBoxes.size(); i++) { // four in a row
            numbers.add(numberBoxes.get(i), i % NUMBERS_PER_ROW, i / NUMBERS_PER_ROW);
        }
        Label numbersNote = DialogParts.note(MessageKey.NUMBERING_TEXT, NOTE_WIDTH);

        HBox names = new HBox(GAP, new Label(Messages.get(MessageKey.EXPORT_NAMES)));
        names.getChildren().addAll(nameStyle.values());
        names.setAlignment(Pos.CENTER_LEFT);

        List<Node> rows = List.of(
                DialogParts.section(MessageKey.EXPORT_SECTION_PAGES),
                titlePage, characterPage, sort, characterDetails.node(),
                DialogParts.spacedAbove(DialogParts.section(MessageKey.EXPORT_SECTION_NUMBERS)),
                numbers, numbersNote,
                DialogParts.spacedAbove(DialogParts.section(MessageKey.EXPORT_SECTION_LOOK)),
                names, singleBlankLines,
                DialogParts.spacedAbove(DialogParts.section(MessageKey.EXPORT_SECTION_CHARACTERS)),
                marks.node());
        IntStream.range(0, rows.size()).forEach(i -> form.add(rows.get(i), 0, i));
        return rows.size();
    }

    /** The options as chosen. */
    ScriptOptions options() {
        return new ScriptOptions(titlePage.isSelected(), characterPage.isSelected(),
                sortByTakes.isSelected() ? CharacterOrder.BY_TAKES : CharacterOrder.BY_NAME,
                pageNumbers.isSelected(), marks.marks(), characterDetails.selected(), shown.plugins(),
                checked(numbered), checked(nameStyle), singleBlankLines.isSelected(), marks.perCharacter());
    }
}
