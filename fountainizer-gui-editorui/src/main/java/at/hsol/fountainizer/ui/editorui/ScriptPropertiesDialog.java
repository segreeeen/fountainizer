package at.hsol.fountainizer.ui.editorui;

import at.hsol.fountainizer.core.api.Options;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.VPos;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputControl;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.stage.Stage;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Title page and options of a script (spec, 4.17): when a script is created, and later from the File menu. The
 * fields show what the script has; the result goes into its text ({@link ScriptProperties#editOf}).
 */
final class ScriptPropertiesDialog {

    private static final double GAP = 8;
    private static final double SECTION_GAP = 16;
    private static final double INDENT = 24;
    private static final double FIELD_WIDTH = 360;
    private static final double CHARACTER_LIST_WIDTH = 220;
    private static final int TEXT_AREA_ROWS = 3;

    private final Dialog<ScriptProperties> dialog = new Dialog<>();
    private final Map<ScriptProperties.Field, TextInputControl> fields = new EnumMap<>(ScriptProperties.Field.class);
    private final CheckBox titlePage = new CheckBox(Messages.get("export.titlePage"));
    private final CheckBox characterPage = new CheckBox(Messages.get("export.characterPage"));
    private final RadioButton sortByName = new RadioButton(Messages.get("export.sort.name"));
    private final RadioButton sortByTakes = new RadioButton(Messages.get("export.sort.takes"));
    private final CharacterDetailsChoice characterDetails =
            new CharacterDetailsChoice(GAP, INDENT, characterPage.selectedProperty());
    private final CheckBox takeNumbers = new CheckBox(Messages.get("export.takeNumbers"));
    private final CheckBox pageNumbers = new CheckBox(Messages.get("export.pageNumbers"));
    private final CheckBox highlight = new CheckBox(Messages.get("export.highlight"));
    private final ComboBox<String> highlightCharacter = new ComboBox<>();

    private ScriptPropertiesDialog(Stage owner, String scriptName, ScriptProperties current, List<String> characters,
                                   boolean creating) {
        for (ScriptProperties.Field field : ScriptProperties.Field.values()) {
            TextInputControl input;
            if (field.multiline()) {
                TextArea area = new TextArea();
                area.setPrefRowCount(TEXT_AREA_ROWS);
                input = area;
            } else {
                input = new TextField();
            }
            input.setPrefWidth(FIELD_WIDTH);
            input.setText(current.value(field));
            fields.put(field, input);
        }
        if (creating && current.value(ScriptProperties.Field.DATE).isEmpty()) {
            fields.get(ScriptProperties.Field.DATE).setText(LocalDate.now().format(
                    DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
                            .withLocale(Locale.getDefault(Locale.Category.FORMAT))));
        }
        fillOptions(current.options(), characters);

        ButtonType ok = new ButtonType(Messages.get(creating ? "properties.create" : "properties.apply"),
                ButtonBar.ButtonData.OK_DONE);
        dialog.setTitle(Messages.get("properties.title"));
        dialog.setHeaderText(creating ? Messages.get("properties.header.new")
                : Messages.get("properties.header", scriptName));
        dialog.initOwner(owner);
        dialog.setResizable(true);
        dialog.getDialogPane().setContent(form());
        dialog.getDialogPane().getButtonTypes().addAll(ok, ButtonType.CANCEL);
        dialog.setResultConverter(button -> button == ok ? properties() : null);
        dialog.setOnShown(event -> fields.get(ScriptProperties.Field.TITLE).requestFocus());
    }

    /**
     * Asks; none if the user cancels. {@code characters} are the ones of the script, to highlight one; {@code creating}
     * for a new script (its date is today's).
     */
    static Optional<ScriptProperties> show(Stage owner, String scriptName, ScriptProperties current,
                                           List<String> characters, boolean creating) {
        return new ScriptPropertiesDialog(owner, scriptName, current, characters, creating).dialog.showAndWait();
    }

    private void fillOptions(ScriptOptions options, List<String> characters) {
        titlePage.setSelected(options.titlePage());
        characterPage.setSelected(options.characterPage());
        ToggleGroup sort = new ToggleGroup();
        sortByName.setToggleGroup(sort);
        sortByTakes.setToggleGroup(sort);
        sort.selectToggle(options.sort() == Options.SortMode.BY_TAKE_COUNT ? sortByTakes : sortByName);
        sortByName.disableProperty().bind(characterPage.selectedProperty().not());
        sortByTakes.disableProperty().bind(characterPage.selectedProperty().not());
        characterDetails.select(options.characterDetails());
        takeNumbers.setSelected(options.takeNumbers());
        pageNumbers.setSelected(options.pageNumbers());

        // the characters of the script, and the highlighted one even if it does not speak (yet)
        List<String> names = new ArrayList<>(characters);
        String chosen = names.stream().filter(name -> name.equalsIgnoreCase(options.highlight())).findFirst()
                .orElse(null);
        if (chosen == null && !options.highlight().isEmpty()) {
            chosen = options.highlight();
            names.add(chosen);
        }
        highlightCharacter.getItems().setAll(names);
        highlightCharacter.setPrefWidth(CHARACTER_LIST_WIDTH);
        highlightCharacter.setPromptText(Messages.get(names.isEmpty()
                ? "export.highlight.noCharacters" : "export.highlight.choose"));
        highlightCharacter.setValue(chosen);
        highlight.setSelected(chosen != null);
        highlight.setDisable(names.isEmpty());
        highlightCharacter.disableProperty().bind(highlight.disabledProperty());
        highlightCharacter.valueProperty().addListener((observable, oldName, name) -> {
            if (name != null) {
                highlight.setSelected(true); // choosing a character means highlighting it
            }
        });
    }

    private GridPane form() {
        GridPane form = new GridPane();
        form.setHgap(GAP);
        form.setVgap(GAP);
        form.setPadding(new Insets(GAP));
        int row = 0;
        form.add(section("properties.section.titlePage"), 0, row++, 2, 1);
        for (ScriptProperties.Field field : ScriptProperties.Field.values()) {
            Label label = new Label(Messages.get("properties.field." + field.name().toLowerCase(Locale.ROOT)));
            GridPane.setValignment(label, field.multiline() ? VPos.TOP : VPos.CENTER);
            if (field.multiline()) {
                GridPane.setMargin(label, new Insets(4, 0, 0, 0)); // level with the first line of text
            }
            form.add(label, 0, row);
            form.add(fields.get(field), 1, row++);
        }
        Label note = new Label(Messages.get("properties.note"));
        note.getStyleClass().add("settings-note");
        note.setWrapText(true);
        note.setMaxWidth(FIELD_WIDTH);
        form.add(note, 1, row++);

        Label print = section("properties.section.print");
        GridPane.setMargin(print, new Insets(SECTION_GAP, 0, 0, 0));
        form.add(print, 0, row++, 2, 1);
        HBox sort = new HBox(GAP, new Label(Messages.get("export.sort")), sortByName, sortByTakes);
        sort.setAlignment(Pos.CENTER_LEFT);
        sort.setPadding(new Insets(0, 0, 0, INDENT));
        HBox highlightRow = new HBox(GAP, highlight, highlightCharacter);
        highlightRow.setAlignment(Pos.CENTER_LEFT);
        form.add(titlePage, 1, row++);
        form.add(characterPage, 1, row++);
        form.add(sort, 1, row++);
        form.add(characterDetails.node(), 1, row++);
        form.add(takeNumbers, 1, row++);
        form.add(pageNumbers, 1, row++);
        form.add(highlightRow, 1, row++);
        Label printNote = new Label(Messages.get("properties.print.note"));
        printNote.getStyleClass().add("settings-note");
        printNote.setWrapText(true);
        printNote.setMaxWidth(FIELD_WIDTH);
        form.add(printNote, 1, row);
        return form;
    }

    private ScriptProperties properties() {
        Map<ScriptProperties.Field, String> values = new EnumMap<>(ScriptProperties.Field.class);
        fields.forEach((field, input) -> values.put(field, input.getText()));
        String character = highlight.isSelected() && highlightCharacter.getValue() != null
                ? highlightCharacter.getValue() : "";
        return new ScriptProperties(values, new ScriptOptions(titlePage.isSelected(), characterPage.isSelected(),
                sortByTakes.isSelected() ? Options.SortMode.BY_TAKE_COUNT : Options.SortMode.BY_NAME,
                takeNumbers.isSelected(), pageNumbers.isSelected(), character, characterDetails.selected()));
    }

    private static Label section(String key) {
        Label label = new Label(Messages.get(key));
        label.getStyleClass().add("settings-section");
        return label;
    }
}
