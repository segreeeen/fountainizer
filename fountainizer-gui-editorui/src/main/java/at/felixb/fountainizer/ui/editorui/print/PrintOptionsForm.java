package at.felixb.fountainizer.ui.editorui.print;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.core.api.types.TextEmphasis;
import at.felixb.fountainizer.ui.editorui.common.DialogParts;
import at.felixb.fountainizer.ui.editorui.common.MessageKey;
import at.felixb.fountainizer.ui.editorui.common.Messages;
import at.felixb.fountainizer.ui.editorui.print.CharacterDetailsChoice;
import at.felixb.fountainizer.ui.editorui.print.ScriptOptions;
import javafx.beans.binding.BooleanExpression;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static at.felixb.fountainizer.ui.editorui.common.DialogParts.GAP;

/**
 * How a script is printed: title page, character page (sorted, with which details), what is numbered, how the names
 * over dialogues are set apart, whether empty lines are joined, a highlighted character. The fields of the dialog of
 * the export settings ({@link ExportOptionsDialog}).
 */
final class PrintOptionsForm {

    private static final double CHARACTER_LIST_WIDTH = 220;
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
    private final CheckBox highlight = new CheckBox(Messages.get(MessageKey.EXPORT_HIGHLIGHT));
    private final ComboBox<String> highlightCharacter = new ComboBox<>();

    /**
     * The fields, set to {@code options}; {@code characters} are the ones that can be highlighted. The highlighted
     * one is chosen if it is one of them, case aside.
     */
    PrintOptionsForm(ScriptOptions options, List<String> characters) {
        titlePage.setSelected(options.titlePage());
        characterPage.setSelected(options.characterPage());
        ToggleGroup sort = new ToggleGroup();
        Stream.of(sortByName, sortByTakes).forEach(button -> {
            button.setToggleGroup(sort);
            button.disableProperty().bind(characterPage.selectedProperty().not());
        });
        sort.selectToggle(options.sort() == Options.SortMode.BY_TAKE_COUNT ? sortByTakes : sortByName);
        characterDetails.select(options.characterDetails());
        Numbering numbering = new Numbering(options.pageNumbers(), options.takeNumbers(), options.numbered());
        pageNumbers.setSelected(numbering.pages());
        Numbering.KINDS.forEach((type, key) -> {
            CheckBox box = new CheckBox(Messages.get(key));
            box.setSelected(numbering.contains(type));
            numbered.put(type, box);
        });
        nameStyle.put(TextEmphasis.BOLD, new CheckBox(Messages.get(MessageKey.EXPORT_NAMES_BOLD)));
        nameStyle.put(TextEmphasis.ITALIC, new CheckBox(Messages.get(MessageKey.EXPORT_NAMES_ITALIC)));
        nameStyle.put(TextEmphasis.UNDERLINE, new CheckBox(Messages.get(MessageKey.EXPORT_NAMES_UNDERLINE)));
        nameStyle.forEach((emphasis, box) -> box.setSelected(options.characterStyle().contains(emphasis)));
        singleBlankLines.setSelected(options.singleBlankLines());
        singleBlankLines.setTooltip(new Tooltip(Messages.get(MessageKey.EXPORT_SINGLE_BLANK_LINES_TIP)));
        showCharacters(characters, options.highlight());
    }

    private void showCharacters(List<String> characters, String highlighted) {
        Optional<String> chosen = characters.stream().filter(name -> name.equalsIgnoreCase(highlighted)).findFirst();
        highlightCharacter.getItems().setAll(characters);
        highlightCharacter.setPrefWidth(CHARACTER_LIST_WIDTH);
        highlightCharacter.setPromptText(Messages.get(characters.isEmpty()
                ? MessageKey.EXPORT_HIGHLIGHT_NO_CHARACTERS : MessageKey.EXPORT_HIGHLIGHT_CHOOSE));
        highlightCharacter.setValue(chosen.orElse(null));
        highlight.setSelected(chosen.isPresent());
        highlight.setDisable(characters.isEmpty());
        highlightCharacter.disableProperty().bind(highlight.disabledProperty());
        highlightCharacter.valueProperty().addListener((observable, oldName, name) -> {
            if (name != null) {
                highlight.setSelected(true); // choosing a character means highlighting it
            }
        });
    }

    /**
     * Puts the fields into {@code form}, in column 0 from row 0, in sections with a title: the pages printed, what is
     * numbered, how the script looks, the character highlighted; gives the next free row.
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
        Label numbersNote = DialogParts.note(new Label(Messages.get(MessageKey.NUMBERING_TEXT)));
        numbersNote.setPrefWidth(NOTE_WIDTH);
        numbersNote.setMinHeight(Region.USE_PREF_SIZE);

        HBox names = new HBox(GAP, new Label(Messages.get(MessageKey.EXPORT_NAMES)));
        names.getChildren().addAll(nameStyle.values());
        names.setAlignment(Pos.CENTER_LEFT);

        HBox highlightRow = new HBox(GAP, highlight, highlightCharacter);
        highlightRow.setAlignment(Pos.CENTER_LEFT);

        List<Node> rows = List.of(
                DialogParts.section(MessageKey.EXPORT_SECTION_PAGES),
                titlePage, characterPage, sort, characterDetails.node(),
                DialogParts.spacedAbove(DialogParts.section(MessageKey.EXPORT_SECTION_NUMBERS)),
                numbers, numbersNote,
                DialogParts.spacedAbove(DialogParts.section(MessageKey.EXPORT_SECTION_LOOK)),
                names, singleBlankLines,
                DialogParts.spacedAbove(DialogParts.section(MessageKey.EXPORT_SECTION_CHARACTERS)),
                highlightRow);
        IntStream.range(0, rows.size()).forEach(i -> form.add(rows.get(i), 0, i));
        return rows.size();
    }

    /** True while a character is to be highlighted, but none is chosen: nothing to print yet. */
    BooleanExpression highlightIncomplete() {
        return highlight.selectedProperty().and(highlightCharacter.valueProperty().isNull());
    }

    /** The options as chosen. */
    ScriptOptions options() {
        String character = highlight.isSelected() && highlightCharacter.getValue() != null
                ? highlightCharacter.getValue() : "";
        Set<TextEmphasis> style = nameStyle.entrySet().stream().filter(entry -> entry.getValue().isSelected())
                .map(Map.Entry::getKey).collect(Collectors.toSet());
        return new ScriptOptions(titlePage.isSelected(), characterPage.isSelected(),
                sortByTakes.isSelected() ? Options.SortMode.BY_TAKE_COUNT : Options.SortMode.BY_NAME,
                numbered.get(LineType.CHARACTER).isSelected(), pageNumbers.isSelected(), character,
                characterDetails.selected())
                .withPrint(numbered.entrySet().stream().filter(entry -> entry.getKey() != LineType.CHARACTER)
                        .filter(entry -> entry.getValue().isSelected()).map(Map.Entry::getKey)
                        .collect(Collectors.toSet()), style, singleBlankLines.isSelected());
    }
}
