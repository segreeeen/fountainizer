package at.hsol.fountainizer.ui.editorui.print;

import at.hsol.fountainizer.core.api.Options;
import at.hsol.fountainizer.ui.editorui.common.DialogParts;
import at.hsol.fountainizer.ui.editorui.common.MessageKey;
import at.hsol.fountainizer.ui.editorui.common.Messages;
import at.hsol.fountainizer.ui.editorui.print.CharacterDetailsChoice;
import at.hsol.fountainizer.ui.editorui.print.ScriptOptions;
import javafx.beans.binding.BooleanExpression;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;

import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static at.hsol.fountainizer.ui.editorui.common.DialogParts.GAP;

/**
 * How a script is printed: title page, character page (sorted, with which details), take and page numbers, a
 * highlighted character. The same fields in the export (spec, 4.4) and in the properties of a script (4.17).
 */
final class PrintOptionsForm {

    private static final double CHARACTER_LIST_WIDTH = 220;

    private final CheckBox titlePage = new CheckBox(Messages.get(MessageKey.EXPORT_TITLE_PAGE));
    private final CheckBox characterPage = new CheckBox(Messages.get(MessageKey.EXPORT_CHARACTER_PAGE));
    private final RadioButton sortByName = new RadioButton(Messages.get(MessageKey.EXPORT_SORT_NAME));
    private final RadioButton sortByTakes = new RadioButton(Messages.get(MessageKey.EXPORT_SORT_TAKES));
    private final CharacterDetailsChoice characterDetails =
            new CharacterDetailsChoice(GAP, DialogParts.INDENT, characterPage.selectedProperty());
    private final CheckBox takeNumbers = new CheckBox(Messages.get(MessageKey.EXPORT_TAKE_NUMBERS));
    private final CheckBox pageNumbers = new CheckBox(Messages.get(MessageKey.EXPORT_PAGE_NUMBERS));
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
        takeNumbers.setSelected(options.takeNumbers());
        pageNumbers.setSelected(options.pageNumbers());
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
     * Puts the fields into {@code form}, one below the other in {@code column} from {@code row}, each over
     * {@code columnSpan} columns; gives the next free row.
     */
    int addTo(GridPane form, int row, int column, int columnSpan) {
        HBox sort = DialogParts.indented(new HBox(GAP, new Label(Messages.get(MessageKey.EXPORT_SORT)), sortByName,
                sortByTakes));
        sort.setAlignment(Pos.CENTER_LEFT);
        HBox highlightRow = new HBox(GAP, highlight, highlightCharacter);
        highlightRow.setAlignment(Pos.CENTER_LEFT);
        List<Node> rows = List.of(titlePage, characterPage, sort, characterDetails.node(), takeNumbers, pageNumbers,
                highlightRow);
        IntStream.range(0, rows.size()).forEach(i -> form.add(rows.get(i), column, row + i, columnSpan, 1));
        return row + rows.size();
    }

    /** True while a character is to be highlighted, but none is chosen: nothing to print yet. */
    BooleanExpression highlightIncomplete() {
        return highlight.selectedProperty().and(highlightCharacter.valueProperty().isNull());
    }

    /** The options as chosen. */
    ScriptOptions options() {
        String character = highlight.isSelected() && highlightCharacter.getValue() != null
                ? highlightCharacter.getValue() : "";
        return new ScriptOptions(titlePage.isSelected(), characterPage.isSelected(),
                sortByTakes.isSelected() ? Options.SortMode.BY_TAKE_COUNT : Options.SortMode.BY_NAME,
                takeNumbers.isSelected(), pageNumbers.isSelected(), character, characterDetails.selected());
    }
}
