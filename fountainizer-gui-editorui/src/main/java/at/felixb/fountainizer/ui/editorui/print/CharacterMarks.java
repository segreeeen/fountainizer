package at.felixb.fountainizer.ui.editorui.print;

import at.felixb.fountainizer.core.api.types.Rgb;
import at.felixb.fountainizer.ui.editorui.common.DialogParts;
import at.felixb.fountainizer.ui.editorui.common.MessageKey;
import at.felixb.fountainizer.ui.editorui.common.Messages;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ColorPicker;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static at.felixb.fountainizer.ui.editorui.common.DialogParts.GAP;

/**
 * Which characters are marked in print, each in its colour, and whether they share one script or each gets a script
 * of its own: a list of the characters with a box and a colour field each, "All" and "None" above it, a search field
 * for long lists, the choice of the two kinds below it.
 * <p>
 * A character chosen for the first time gets the next free colour ({@link MarkColours#next}); one chosen again gets
 * the colour it had, as long as the list is shown. The colour field of a character not chosen is off.
 */
final class CharacterMarks {

    /** From how many characters on the list has a search field. */
    static final int SEARCH_FROM = 16;
    private static final double LIST_HEIGHT = 220;
    private static final double NAME_WIDTH = 220;
    private static final double SEARCH_WIDTH = 200;

    /** The row of one character. */
    private record Row(String name, CheckBox box, ColorPicker colour, HBox node) {
    }

    private final List<Row> rows = new ArrayList<>();
    /** The chosen characters, in the order they were chosen. */
    private final Set<String> chosen = new LinkedHashSet<>();
    /** The colour each character had, also those no longer chosen. */
    private final Map<String, Rgb> colours = new HashMap<>();
    private final VBox list = new VBox(GAP / 2);
    private final TextField search = new TextField();
    private final RadioButton oneScript = new RadioButton(Messages.get(MessageKey.MARK_ONE_SCRIPT));
    private final RadioButton scriptPerCharacter = new RadioButton(Messages.get(MessageKey.MARK_SCRIPT_PER_CHARACTER));
    /** While the rows are set by the code: their changes are not the user's. */
    private boolean filling;

    /**
     * The list of {@code characters}, and of the marked ones that are not among them (they may not speak yet), with
     * {@code marks} chosen in their colours; a marked character is one of {@code characters} with case aside.
     */
    CharacterMarks(List<String> characters, Map<String, Rgb> marks, boolean perCharacter) {
        List<String> names = new ArrayList<>(characters);
        marks.keySet().stream().filter(name -> find(names, name).isEmpty()).forEach(names::add);
        filling = true;
        try {
            for (String name : names) { // a row for each
                rows.add(row(name));
            }
            marks.forEach((name, colour) -> find(names, name).ifPresent(found -> {
                colours.put(found, colour);
                chosen.add(found);
            }));
            rows.forEach(this::show);
        } finally {
            filling = false;
        }
        ToggleGroup kind = new ToggleGroup();
        oneScript.setToggleGroup(kind);
        scriptPerCharacter.setToggleGroup(kind);
        kind.selectToggle(perCharacter ? scriptPerCharacter : oneScript);
        oneScript.setTooltip(new javafx.scene.control.Tooltip(Messages.get(MessageKey.MARK_ONE_SCRIPT_TIP)));
        scriptPerCharacter.setTooltip(new javafx.scene.control.Tooltip(
                Messages.get(MessageKey.MARK_SCRIPT_PER_CHARACTER_TIP)));
        search.setPromptText(Messages.get(MessageKey.MARK_SEARCH));
        search.setPrefWidth(SEARCH_WIDTH);
        search.textProperty().addListener((observable, before, text) -> filter(text));
        kindsFollowChoice();
    }

    private static Optional<String> find(List<String> names, String name) {
        return names.stream().filter(candidate -> candidate.equalsIgnoreCase(name)).findFirst();
    }

    private Row row(String name) {
        CheckBox box = new CheckBox(name);
        box.setPrefWidth(NAME_WIDTH);
        box.setMnemonicParsing(false);
        ColorPicker colour = new ColorPicker();
        colour.getStyleClass().add(ColorPicker.STYLE_CLASS_BUTTON);
        colour.setStyle("-fx-color-label-visible: false;");
        MarkColours.PALETTE.forEach(rgb -> colour.getCustomColors().add(fx(rgb)));
        HBox node = new HBox(GAP, box, colour);
        node.setAlignment(Pos.CENTER_LEFT);
        Row row = new Row(name, box, colour, node);
        box.selectedProperty().addListener((observable, before, selected) -> {
            if (!filling) {
                choose(row, selected);
            }
        });
        colour.valueProperty().addListener((observable, before, value) -> {
            if (!filling && value != null && chosen.contains(name)) {
                colours.put(name, rgb(value));
            }
        });
        list.getChildren().add(node);
        return row;
    }

    /** The user chose a character or took it away. */
    private void choose(Row row, boolean selected) {
        if (selected) {
            colours.computeIfAbsent(row.name(), name -> MarkColours.next(chosenColours()));
            chosen.add(row.name());
        } else {
            chosen.remove(row.name());
        }
        filling = true;
        try {
            show(row);
        } finally {
            filling = false;
        }
        kindsFollowChoice();
    }

    private List<Rgb> chosenColours() {
        return chosen.stream().map(colours::get).toList();
    }

    /** Shows in the row whether its character is chosen, and its colour. */
    private void show(Row row) {
        boolean selected = chosen.contains(row.name());
        row.box().setSelected(selected);
        row.colour().setDisable(!selected);
        Rgb colour = colours.get(row.name());
        row.colour().setValue(colour == null ? Color.WHITE : fx(colour));
    }

    /** The choice between one script and one per character counts only with a character chosen. */
    private void kindsFollowChoice() {
        oneScript.setDisable(chosen.isEmpty());
        scriptPerCharacter.setDisable(chosen.isEmpty());
    }

    /** Shows only the characters whose names contain {@code text}, case aside; all for an empty text. */
    private void filter(String text) {
        String wanted = text.strip().toLowerCase(Locale.ROOT);
        for (Row row : rows) {
            boolean shown = row.name().toLowerCase(Locale.ROOT).contains(wanted);
            row.node().setVisible(shown);
            row.node().setManaged(shown);
        }
    }

    /** Chooses all characters shown, or takes all shown away. */
    private void chooseShown(boolean selected) {
        rows.stream().filter(row -> row.node().isVisible()).forEach(row -> row.box().setSelected(selected));
    }

    /** The list with its buttons, search field and the choice of the kind. */
    Node node() {
        if (rows.isEmpty()) {
            return DialogParts.note(new Label(Messages.get(MessageKey.EXPORT_HIGHLIGHT_NO_CHARACTERS)));
        }
        Button all = new Button(Messages.get(MessageKey.MARK_ALL));
        all.setOnAction(event -> chooseShown(true));
        Button none = new Button(Messages.get(MessageKey.MARK_NONE));
        none.setOnAction(event -> chooseShown(false));
        HBox buttons = new HBox(GAP, all, none);
        buttons.setAlignment(Pos.CENTER_LEFT);
        if (rows.size() >= SEARCH_FROM) {
            Region space = new Region();
            HBox.setHgrow(space, Priority.ALWAYS);
            buttons.getChildren().addAll(space, search);
        }
        ScrollPane scroll = new ScrollPane(list);
        scroll.setFitToWidth(true);
        scroll.setPrefViewportHeight(Math.min(LIST_HEIGHT, rows.size() * 32.0));
        scroll.setMaxHeight(LIST_HEIGHT + 8);
        HBox kinds = new HBox(2 * GAP, oneScript, scriptPerCharacter);
        return new VBox(GAP, buttons, scroll, kinds);
    }

    /** The chosen characters with their colours, in the order they were chosen. */
    Map<String, Rgb> marks() {
        Map<String, Rgb> marks = new LinkedHashMap<>();
        chosen.forEach(name -> marks.put(name, colours.get(name)));
        return marks;
    }

    /** Whether each chosen character gets a script of its own. */
    boolean perCharacter() {
        return scriptPerCharacter.isSelected();
    }

    private static Color fx(Rgb rgb) {
        return Color.rgb(rgb.red(), rgb.green(), rgb.blue());
    }

    private static Rgb rgb(Color color) {
        return new Rgb((int) Math.round(color.getRed() * 255), (int) Math.round(color.getGreen() * 255),
                (int) Math.round(color.getBlue() * 255));
    }
}
