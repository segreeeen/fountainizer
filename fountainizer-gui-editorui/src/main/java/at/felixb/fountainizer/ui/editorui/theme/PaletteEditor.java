package at.felixb.fountainizer.ui.editorui.theme;

import at.felixb.fountainizer.ui.editorui.common.DialogParts;
import at.felixb.fountainizer.ui.editorui.common.MessageKey;
import at.felixb.fountainizer.ui.editorui.common.Messages;
import at.felixb.fountainizer.ui.editorui.theme.Palette;
import at.felixb.fountainizer.ui.editorui.theme.PaletteRole;
import at.felixb.fountainizer.ui.editorui.theme.Palettes;
import javafx.beans.binding.Bindings;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ColorPicker;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputDialog;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.Border;
import javafx.scene.layout.BorderStroke;
import javafx.scene.layout.BorderStrokeStyle;
import javafx.scene.layout.BorderWidths;
import javafx.scene.layout.CornerRadii;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontPosture;
import javafx.scene.text.FontWeight;

import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static at.felixb.fountainizer.ui.editorui.common.DialogParts.GAP;

/**
 * Chooses and changes the color palette, in the settings: a color picker and a hex field for every
 * role, and a preview of a few script lines. Built-in palettes stay as they are: changing one makes an own copy.
 * Nothing is saved here; {@link #changes()} tells what to save once the settings are confirmed.
 */
public final class PaletteEditor {

    /**
     * What changed: own palettes to write and to delete, and the palette chosen.
     */
    public record Changes(List<Palette> saved, Set<String> deleted, Palette selected) {
    }

    private static final double SECTION_GAP = 12;
    private static final int HEX_COLUMNS = 7;
    private static final double CHOOSER_WIDTH = 240;
    private static final double PREVIEW_WIDTH = 330;
    private static final double PREVIEW_FONT_SIZE = 13;
    private static final double LINE_NUMBER_WIDTH = 28;
    private static final double CARET_WIDTH = 1.5;
    private static final double LINE_HEIGHT = 20;
    private static final double ACCENT_LINE = 2;

    private final ObservableList<Palette> palettes = FXCollections.observableArrayList();
    private final ComboBox<Palette> chooser = new ComboBox<>(palettes);
    private final Map<PaletteRole, ColorPicker> pickers = new EnumMap<>(PaletteRole.class);
    private final Map<PaletteRole, TextField> hexFields = new EnumMap<>(PaletteRole.class);
    private final Button copy = new Button(Messages.get(MessageKey.PALETTE_COPY));
    private final Button rename = new Button(Messages.get(MessageKey.PALETTE_RENAME));
    private final Button delete = new Button(Messages.get(MessageKey.PALETTE_DELETE));
    private final Button reset = new Button(Messages.get(MessageKey.PALETTE_RESET));
    private final VBox preview = new VBox();
    private final Set<String> changed = new LinkedHashSet<>();
    private final Set<String> deleted = new LinkedHashSet<>();
    private final Node node;
    /** While the fields are filled from a palette, their changes are not changes of the palette. */
    private boolean filling;

    public PaletteEditor(List<Palette> custom, Palette selected) {
        palettes.addAll(Palettes.builtIn());
        palettes.addAll(custom);
        chooser.setPrefWidth(CHOOSER_WIDTH);
        chooser.setCellFactory(list -> new PaletteCell());
        chooser.setButtonCell(new PaletteCell());
        chooser.valueProperty().addListener((observable, oldPalette, palette) -> {
            if (palette != null) {
                show(palette);
            }
        });
        copy.setOnAction(event -> add(chooser.getValue().copy(Palettes.newId(),
                uniqueName(Messages.get(MessageKey.PALETTE_COPY_NAME, chooser.getValue().name())))));
        rename.setOnAction(event -> rename());
        delete.setOnAction(event -> delete());
        reset.setOnAction(event -> template(chooser.getValue())
                .ifPresent(template -> replace(chooser.getValue().withColorsOf(template))));
        rename.disableProperty().bind(Bindings.createBooleanBinding(
                () -> chooser.getValue() == null || chooser.getValue().builtIn(), chooser.valueProperty()));
        delete.disableProperty().bind(rename.disableProperty());
        reset.disableProperty().bind(Bindings.createBooleanBinding(() -> template(chooser.getValue())
                .map(template -> template.colors().equals(chooser.getValue().colors())).orElse(true),
                chooser.valueProperty()));
        node = layout();
        chooser.setValue(palettes.stream().filter(palette -> palette.id().equals(selected.id())).findFirst()
                .orElse(palettes.getFirst()));
    }

    public Node node() {
        return node;
    }

    public Changes changes() {
        List<Palette> saved = palettes.stream().filter(palette -> changed.contains(palette.id())).toList();
        return new Changes(saved, Set.copyOf(deleted), chooser.getValue());
    }

    /**
     * The changes are used now: from here on, {@link #changes()} gives only what changes after this, and the palette
     * chosen.
     */
    public void applied() {
        changed.clear();
        deleted.clear();
    }

    // ---- Changing palettes ----

    private void change(PaletteRole role, Color color) {
        Palette palette = chooser.getValue();
        if (filling || palette.color(role).equals(color)) {
            return;
        }
        if (palette.builtIn()) {
            // built-in palettes stay as they are: the change goes to an own copy
            String name = uniqueName(Messages.get(MessageKey.PALETTE_OWN_NAME, palette.name()));
            palette = palette.copy(Palettes.newId(), name);
            palettes.add(palette);
        }
        replace(palette.with(role, color));
    }

    private void add(Palette palette) {
        palettes.add(palette);
        changed.add(palette.id());
        chooser.setValue(palette);
    }

    /** Puts {@code palette} in place of the one with its id and shows it. */
    private void replace(Palette palette) {
        palettes.replaceAll(old -> old.id().equals(palette.id()) ? palette : old);
        changed.add(palette.id());
        chooser.setValue(palette);
    }

    private void rename() {
        Palette palette = chooser.getValue();
        TextInputDialog dialog = new TextInputDialog(palette.name());
        dialog.setTitle(Messages.get(MessageKey.PALETTE_RENAME_TITLE));
        dialog.setHeaderText(null);
        dialog.setContentText(Messages.get(MessageKey.PALETTE_RENAME_LABEL));
        dialog.initOwner(node.getScene().getWindow());
        Theme.openAtContentSize(dialog);
        dialog.showAndWait().map(String::strip).filter(name -> !name.isEmpty())
                .ifPresent(name -> replace(palette.named(name)));
    }

    private void delete() {
        Palette palette = chooser.getValue();
        Palette template = template(palette).orElseGet(Palettes::standard);
        palettes.remove(palette);
        changed.remove(palette.id());
        deleted.add(palette.id());
        chooser.setValue(template);
    }

    /** The built-in palette an own palette was made from; none for a built-in one. */
    private static Optional<Palette> template(Palette palette) {
        return Optional.ofNullable(palette).filter(own -> !own.builtIn())
                .flatMap(own -> Optional.ofNullable(own.template())).flatMap(Palettes::builtIn);
    }

    /** {@code name}, or with a number behind it if a palette has that name already: "Nord – eigene 2". */
    private String uniqueName(String name) {
        Stream<String> numbered = IntStream.iterate(2, number -> number + 1).mapToObj(number -> name + " " + number);
        return Stream.concat(Stream.of(name), numbered).filter(candidate -> !hasName(candidate)).findFirst()
                .orElseThrow();
    }

    private boolean hasName(String name) {
        return palettes.stream().anyMatch(palette -> palette.name().equalsIgnoreCase(name));
    }

    // ---- Showing a palette ----

    private void show(Palette palette) {
        filling = true;
        try {
            Stream.of(PaletteRole.values()).forEach(role -> {
                pickers.get(role).setValue(palette.color(role));
                hexFields.get(role).setText(Palette.hex(palette.color(role)));
            });
        } finally {
            filling = false;
        }
        showPreview(palette);
    }

    private Node layout() {
        Label paletteLabel = new Label(Messages.get(MessageKey.PALETTE_LABEL));
        HBox top = new HBox(GAP, paletteLabel, chooser, copy, rename, delete, reset);
        top.setAlignment(Pos.CENTER_LEFT);
        Label note = DialogParts.note(MessageKey.PALETTE_NOTE);

        GridPane colors = new GridPane();
        colors.setHgap(GAP);
        colors.setVgap(GAP / 2);
        int column = 0;
        int row = 0;
        for (PaletteRole.Section section : PaletteRole.Section.values()) { // a loop: it places rows and columns
            if (section == PaletteRole.Section.LINE_TYPES) {
                column = 3; // the line types beside interface and editor
                row = 0;
            }
            Label title = DialogParts.section(section.messageKey());
            GridPane.setMargin(title, new Insets(row > 0 ? SECTION_GAP : 0, 0, 0, column > 0 ? 2 * GAP : 0));
            colors.add(title, column, row++, 3, 1);
            for (PaletteRole role : PaletteRole.values()) { // it places rows and columns
                if (role.section() == section) {
                    Label label = new Label(Messages.get(role.messageKey()));
                    if (column > 0) {
                        GridPane.setMargin(label, new Insets(0, 0, 0, 2 * GAP)); // space between the two columns
                    }
                    colors.add(label, column, row);
                    colors.add(picker(role), column + 1, row);
                    colors.add(hexField(role), column + 2, row++);
                }
            }
        }

        preview.setPrefWidth(PREVIEW_WIDTH);
        preview.setMinWidth(PREVIEW_WIDTH);
        VBox previewBox = new VBox(GAP / 2, DialogParts.section(MessageKey.PALETTE_PREVIEW), preview);
        HBox main = new HBox(2 * GAP, colors, previewBox);

        VBox box = new VBox(GAP, top, note, main);
        box.setPadding(new Insets(GAP));
        return box;
    }

    private ColorPicker picker(PaletteRole role) {
        ColorPicker picker = new ColorPicker();
        picker.getStyleClass().addAll(ColorPicker.STYLE_CLASS_BUTTON, "palette-color-picker");
        picker.setOnAction(event -> change(role, picker.getValue()));
        pickers.put(role, picker);
        return picker;
    }

    private TextField hexField(PaletteRole role) {
        TextField field = new TextField();
        field.setPrefColumnCount(HEX_COLUMNS);
        field.getStyleClass().add("palette-hex");
        Runnable take = () -> {
            Palette.parseHex(field.getText()).ifPresent(color -> change(role, color));
            field.setText(Palette.hex(chooser.getValue().color(role))); // also undoes what is not a color
        };
        field.setOnAction(event -> take.run());
        field.focusedProperty().addListener((observable, wasFocused, focused) -> {
            if (!focused && !filling) {
                take.run();
            }
        });
        hexFields.put(role, field);
        return field;
    }


    // ---- Preview ----

    /** A few script lines as the editor shows them, on a window in the palette's colors. */
    private void showPreview(Palette palette) {
        Label tab = new Label(Messages.get(MessageKey.PALETTE_PREVIEW_TAB));
        textFill(tab, palette.color(PaletteRole.UI_TEXT));
        tab.setPadding(new Insets(GAP / 2, GAP, GAP / 2, GAP));
        tab.setBorder(new Border(new BorderStroke(null, null, palette.color(PaletteRole.ACCENT), null,
                null, null, BorderStrokeStyle.SOLID, null, CornerRadii.EMPTY,
                new BorderWidths(0, 0, ACCENT_LINE, 0), Insets.EMPTY)));

        VBox lines = new VBox();
        lines.setBackground(background(palette.color(PaletteRole.EDITOR_BACKGROUND)));
        int number = 1;
        lines.getChildren().add(line(palette, number++, false, text(palette, PaletteRole.HEADING,
                MessageKey.PALETTE_PREVIEW_HEADING, FontWeight.BOLD, FontPosture.REGULAR)));
        lines.getChildren().add(line(palette, number++, false));
        lines.getChildren().add(line(palette, number++, false, text(palette, PaletteRole.ACTION,
                MessageKey.PALETTE_PREVIEW_ACTION, FontWeight.NORMAL, FontPosture.REGULAR)));
        lines.getChildren().add(line(palette, number++, false));
        lines.getChildren().add(line(palette, number++, true, text(palette, PaletteRole.CHARACTER,
                MessageKey.PALETTE_PREVIEW_CHARACTER, FontWeight.BOLD, FontPosture.REGULAR), caret(palette)));
        lines.getChildren().add(line(palette, number++, false, text(palette, PaletteRole.PARENTHETICAL,
                MessageKey.PALETTE_PREVIEW_PARENTHETICAL, FontWeight.NORMAL, FontPosture.ITALIC)));
        lines.getChildren().add(line(palette, number++, false, dialogue(palette)));
        lines.getChildren().add(line(palette, number++, false));
        lines.getChildren().add(line(palette, number++, false, text(palette, PaletteRole.TRANSITION,
                MessageKey.PALETTE_PREVIEW_TRANSITION, FontWeight.BOLD, FontPosture.REGULAR)));
        lines.getChildren().add(line(palette, number++, false));
        lines.getChildren().add(line(palette, number, false, text(palette, PaletteRole.COMMENT,
                MessageKey.PALETTE_PREVIEW_COMMENT, FontWeight.NORMAL, FontPosture.ITALIC)));

        VBox window = new VBox(GAP / 2, tab, lines);
        window.setPadding(new Insets(GAP / 2));
        window.setBackground(background(palette.color(PaletteRole.WINDOW_BACKGROUND)));
        preview.getChildren().setAll(window);
    }

    private static HBox line(Palette palette, int number, boolean current, Node... parts) {
        Label lineNumber = new Label(String.valueOf(number));
        lineNumber.setFont(font(FontWeight.NORMAL, FontPosture.REGULAR));
        textFill(lineNumber, palette.color(PaletteRole.LINE_NUMBER_TEXT));
        lineNumber.setBackground(background(palette.color(PaletteRole.LINE_NUMBER_BACKGROUND)));
        lineNumber.setMinWidth(LINE_NUMBER_WIDTH);
        lineNumber.setAlignment(Pos.CENTER_RIGHT);
        lineNumber.setPadding(new Insets(0, GAP / 2, 0, 0));
        lineNumber.setMaxHeight(Double.MAX_VALUE);
        HBox text = new HBox(parts);
        text.setAlignment(Pos.CENTER_LEFT);
        text.setPadding(new Insets(0, 0, 0, GAP / 2));
        if (current) {
            text.setBackground(background(palette.color(PaletteRole.CURRENT_LINE)));
        }
        HBox line = new HBox(lineNumber, text);
        line.setMinHeight(LINE_HEIGHT);
        line.setPrefHeight(LINE_HEIGHT);
        HBox.setHgrow(text, Priority.ALWAYS);
        return line;
    }

    private static Label text(Palette palette, PaletteRole role, MessageKey key, FontWeight weight,
                              FontPosture posture) {
        return text(palette.color(role), Messages.get(key), weight, posture);
    }

    private static Label text(Color color, String content, FontWeight weight, FontPosture posture) {
        Label text = new Label(content);
        textFill(text, color);
        text.setFont(font(weight, posture));
        text.setMinWidth(Region.USE_PREF_SIZE);
        return text;
    }

    /** The dialogue line, with the part between | selected. */
    private static Node[] dialogue(Palette palette) {
        String[] parts = Messages.get(MessageKey.PALETTE_PREVIEW_DIALOGUE).split("\\|");
        Color color = palette.color(PaletteRole.DIALOGUE);
        Label selected = text(color, parts[1], FontWeight.NORMAL, FontPosture.REGULAR);
        selected.setBackground(background(palette.color(PaletteRole.SELECTION)));
        return new Node[]{text(color, parts[0], FontWeight.NORMAL, FontPosture.REGULAR), selected,
            text(color, parts[2], FontWeight.NORMAL, FontPosture.REGULAR)};
    }

    private static Region caret(Palette palette) {
        Region caret = new Region();
        caret.setMinSize(CARET_WIDTH, PREVIEW_FONT_SIZE);
        caret.setPrefSize(CARET_WIDTH, PREVIEW_FONT_SIZE);
        caret.setBackground(background(palette.color(PaletteRole.CARET)));
        return caret;
    }

    /** Inline: the stylesheets of the dialog would win over a color set in code. */
    private static void textFill(Label label, Color color) {
        label.setStyle("-fx-text-fill: " + Palette.hex(color) + ";");
    }

    private static Font font(FontWeight weight, FontPosture posture) {
        return Font.font("Courier Prime", weight, posture, PREVIEW_FONT_SIZE);
    }

    private static Background background(Color color) {
        return new Background(new BackgroundFill(color, CornerRadii.EMPTY, Insets.EMPTY));
    }

    /** Shows a palette by its name. */
    private static final class PaletteCell extends ListCell<Palette> {
        @Override
        protected void updateItem(Palette palette, boolean empty) {
            super.updateItem(palette, empty);
            setText(empty || palette == null ? null : palette.name());
        }
    }
}
