package at.felixb.fountainizer.ui.editorui.print;

import at.felixb.fountainizer.core.api.parser.extension.TitlePageField;
import at.felixb.fountainizer.ui.editorui.common.DialogParts;
import at.felixb.fountainizer.ui.editorui.common.MessageKey;
import at.felixb.fountainizer.ui.editorui.common.Messages;
import at.felixb.fountainizer.ui.editorui.print.PrintOptionsForm;
import at.felixb.fountainizer.ui.editorui.print.ScriptProperties;
import at.felixb.fountainizer.ui.editorui.script.ParserExtensions;
import at.felixb.fountainizer.ui.editorui.theme.Theme;
import javafx.geometry.Insets;
import javafx.geometry.VPos;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputControl;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.GridPane;
import javafx.stage.Stage;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import static at.felixb.fountainizer.ui.editorui.common.DialogParts.GAP;

/**
 * Title page and options of a script: when a script is created, and later from the File menu. The
 * fields show what the script has; the result goes into its text ({@link ScriptProperties#editOf}). Below the
 * built-in fields of the title page there is one field for each key of the title page of an active parser extension,
 * named by its key; one whose value is printed at the bottom left has several lines, as contact and notes.
 */
public final class ScriptPropertiesDialog {

    private static final double FIELD_WIDTH = 360;
    private static final int TEXT_AREA_ROWS = 3;
    /** Moves the label of a field of several lines down, level with its first line of text. */
    private static final double FIRST_LINE_OFFSET = 4;

    private final Dialog<ScriptProperties> dialog = new Dialog<>();
    private final Map<ScriptProperties.Field, TextInputControl> fields = new EnumMap<>(ScriptProperties.Field.class);
    /** The fields of the keys of parser extensions, by the key, in the order they are shown. */
    private final Map<String, TextInputControl> customFields = new LinkedHashMap<>();
    /** The keys of parser extensions with the labels of their fields. */
    private final Map<String, Label> customLabels = new LinkedHashMap<>();
    private final PrintOptionsForm printOptions;

    private ScriptPropertiesDialog(Stage owner, String scriptName, ScriptProperties current, List<String> characters,
                                   boolean creating) {
        Stream.of(ScriptProperties.Field.values()).forEach(field -> fields.put(field, input(field, current)));
        Map<String, ParserExtensions.CustomTitleField> active = new LinkedHashMap<>();
        ParserExtensions.shared().titlePageFields().forEach(field -> active.put(field.field().key(), field));
        current.customFields().forEach((key, value) -> {
            ParserExtensions.CustomTitleField field = active.get(key);
            boolean multiline = field != null && field.field().place() == TitlePageField.Place.LEFT;
            customFields.put(key, input(multiline, value));
            customLabels.put(key, customLabel(key, multiline, field));
        });
        if (creating && current.value(ScriptProperties.Field.DATE).isEmpty()) {
            fields.get(ScriptProperties.Field.DATE).setText(LocalDate.now().format(
                    DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
                            .withLocale(Locale.getDefault(Locale.Category.FORMAT))));
        }
        String highlighted = current.options().highlight();
        printOptions = new PrintOptionsForm(current.options(), withHighlighted(characters, highlighted));

        ButtonType ok = new ButtonType(
                Messages.get(creating ? MessageKey.PROPERTIES_CREATE : MessageKey.PROPERTIES_APPLY),
                ButtonBar.ButtonData.OK_DONE);
        dialog.setTitle(Messages.get(MessageKey.PROPERTIES_TITLE));
        dialog.setHeaderText(creating ? Messages.get(MessageKey.PROPERTIES_HEADER_NEW)
                : Messages.get(MessageKey.PROPERTIES_HEADER, scriptName));
        dialog.initOwner(owner);
        dialog.setResizable(true);
        dialog.getDialogPane().setContent(form());
        dialog.getDialogPane().getButtonTypes().addAll(ok, ButtonType.CANCEL);
        Theme.openAtContentSize(dialog);
        dialog.setResultConverter(button -> button == ok ? properties() : null);
        dialog.setOnShown(event -> fields.get(ScriptProperties.Field.TITLE).requestFocus());
    }

    /**
     * Asks; none if the user cancels. {@code characters} are the ones of the script, to highlight one; {@code creating}
     * for a new script (its date is today's).
     */
    public static Optional<ScriptProperties> show(Stage owner, String scriptName, ScriptProperties current,
                                           List<String> characters, boolean creating) {
        return new ScriptPropertiesDialog(owner, scriptName, current, characters, creating).dialog.showAndWait();
    }

    private static TextInputControl input(ScriptProperties.Field field, ScriptProperties current) {
        return input(field.multiline(), current.value(field));
    }

    private static TextInputControl input(boolean multiline, String value) {
        TextInputControl input = multiline ? new TextArea() : new TextField();
        if (input instanceof TextArea area) {
            area.setPrefRowCount(TEXT_AREA_ROWS);
        }
        input.setPrefWidth(FIELD_WIDTH);
        input.setText(value);
        return input;
    }

    /** The label of the field of the key {@code key} of a parser extension; it says which extension adds it. */
    private static Label customLabel(String key, boolean multiline, ParserExtensions.CustomTitleField field) {
        Label label = label(key, multiline);
        if (field != null) {
            boolean hidden = field.field().place() == TitlePageField.Place.HIDDEN;
            label.setTooltip(new Tooltip(Messages.get(hidden ? MessageKey.PROPERTIES_CUSTOM_FIELD_HIDDEN
                    : MessageKey.PROPERTIES_CUSTOM_FIELD, field.extensionId())));
        }
        return label;
    }

    /** The characters of the script, and the highlighted one even if it does not speak (yet). */
    static List<String> withHighlighted(List<String> characters, String highlighted) {
        boolean speaks = characters.stream().anyMatch(name -> name.equalsIgnoreCase(highlighted));
        return speaks || highlighted.isEmpty() ? characters
                : Stream.concat(characters.stream(), Stream.of(highlighted)).toList();
    }

    private GridPane form() {
        GridPane form = new GridPane();
        form.setHgap(GAP);
        form.setVgap(GAP);
        form.setPadding(new Insets(GAP));
        form.add(DialogParts.section(MessageKey.PROPERTIES_SECTION_TITLE_PAGE), 0, 0, 2, 1);
        int row = 1;
        for (ScriptProperties.Field field : ScriptProperties.Field.values()) { // the rows count on
            form.add(fieldLabel(field), 0, row);
            form.add(fields.get(field), 1, row++);
        }
        for (Map.Entry<String, TextInputControl> custom : customFields.entrySet()) { // the rows count on
            form.add(customLabels.get(custom.getKey()), 0, row);
            form.add(custom.getValue(), 1, row++);
        }
        form.add(DialogParts.note(MessageKey.PROPERTIES_NOTE, FIELD_WIDTH), 1, row++);
        form.add(DialogParts.spacedAbove(DialogParts.section(MessageKey.PROPERTIES_SECTION_PRINT)), 0, row++, 2, 1);
        row = printOptions.addTo(form, row, 1, 1);
        form.add(DialogParts.note(MessageKey.PROPERTIES_PRINT_NOTE, FIELD_WIDTH), 1, row);
        return form;
    }

    private static Label fieldLabel(ScriptProperties.Field field) {
        return label(Messages.get(field.messageKey()), field.multiline());
    }

    private static Label label(String text, boolean multiline) {
        Label label = new Label(text);
        GridPane.setValignment(label, multiline ? VPos.TOP : VPos.CENTER);
        if (multiline) {
            GridPane.setMargin(label, new Insets(FIRST_LINE_OFFSET, 0, 0, 0));
        }
        return label;
    }

    private ScriptProperties properties() {
        Map<ScriptProperties.Field, String> values = new EnumMap<>(ScriptProperties.Field.class);
        fields.forEach((field, input) -> values.put(field, input.getText()));
        Map<String, String> customValues = new LinkedHashMap<>();
        customFields.forEach((key, input) -> customValues.put(key, input.getText()));
        return new ScriptProperties(values, customValues, printOptions.options());
    }
}
