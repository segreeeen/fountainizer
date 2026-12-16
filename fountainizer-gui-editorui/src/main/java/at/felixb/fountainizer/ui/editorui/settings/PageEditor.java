package at.felixb.fountainizer.ui.editorui.settings;

import at.felixb.fountainizer.core.api.parser.extension.CustomLineType;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.core.api.types.Rgb;
import at.felixb.fountainizer.printer.pdf.PdfHeaderFooter;
import at.felixb.fountainizer.ui.editorui.common.DialogParts;
import at.felixb.fountainizer.ui.editorui.common.FxRgb;
import at.felixb.fountainizer.ui.editorui.common.MessageKey;
import at.felixb.fountainizer.ui.editorui.common.Messages;
import at.felixb.fountainizer.ui.editorui.editor.CustomTypeLook;
import at.felixb.fountainizer.ui.editorui.extension.Registration;
import at.felixb.fountainizer.ui.editorui.script.ParserExtensions;
import at.felixb.fountainizer.ui.editorui.settings.PageSetup;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.ColorPicker;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.paint.Color;
import javafx.util.StringConverter;

import static at.felixb.fountainizer.ui.editorui.common.DialogParts.GAP;

/**
 * The tab "Page" of the settings: paper, template, every margin and spacing in mm, and header and footer of the
 * pages.
 * <ul>
 *   <li>Choosing a template fills in its values; choosing other paper lays the template out for it anew.</li>
 *   <li>Changing a value makes the values the user's own ("Own"); other paper keeps them.</li>
 *   <li>The types of lines of the active parser extensions have a group of their own below the built-in elements,
 *       hidden if there are none. Each shows the spacing that counts: the user's, else the default of the type, else
 *       that of action. Changing a value gives the type a spacing of the user's; "Default" takes it away again.
 *       These spacings do not make the values "Own", and they stay when the template or the paper changes.</li>
 *   <li>Header and footer do not make the values "Own" either and stay when the template or the paper changes. A
 *       note below them says when the top or the bottom margin is too small for them.</li>
 * </ul>
 * Nothing is used before the dialog is confirmed: the result is {@link #pageSetup()}. The group of the parser
 * extensions follows them while the dialog is open, until {@link #close()}.
 */
final class PageEditor {

    private static final double FIELD_WIDTH = 85;
    private static final double MAX_MM = 300;
    private static final double STEP_MM = 0.5;
    private static final double MAX_LINE_PT = 10;
    private static final double STEP_LINE_PT = 0.25;
    private static final List<Side> SIDES = List.of(Side.TOP, Side.BOTTOM, Side.LEFT, Side.RIGHT);
    /** In the order of a script, not of {@link LineType}. */
    private static final List<Element> ORDER = List.of(
            new Element(LineType.HEADING, MessageKey.ELEMENT_HEADING),
            new Element(LineType.ACTION, MessageKey.ELEMENT_ACTION),
            new Element(LineType.CHARACTER, MessageKey.ELEMENT_CHARACTER),
            new Element(LineType.PARENTHETICAL, MessageKey.ELEMENT_PARENTHETICAL),
            new Element(LineType.DIALOGUE, MessageKey.ELEMENT_DIALOGUE),
            new Element(LineType.TRANSITION, MessageKey.ELEMENT_TRANSITION),
            new Element(LineType.CENTERED, MessageKey.ELEMENT_CENTERED),
            new Element(LineType.LYRICS, MessageKey.ELEMENT_LYRICS));
    private static final List<MessageKey> COLUMNS = List.of(MessageKey.PAGE_COLUMN_LEFT, MessageKey.PAGE_COLUMN_RIGHT,
            MessageKey.PAGE_COLUMN_BEFORE, MessageKey.PAGE_COLUMN_AFTER, MessageKey.PAGE_COLUMN_ALIGN);

    /** An element of the script with its own spacing, and its name. */
    private record Element(LineType type, MessageKey messageKey) {
    }

    /** A template, or the user's own values. */
    private enum Choice {
        FOUNTAINIZER(MessageKey.PAGE_TEMPLATE_FOUNTAINIZER),
        HOLLYWOOD(MessageKey.PAGE_TEMPLATE_HOLLYWOOD),
        CUSTOM(MessageKey.PAGE_TEMPLATE_CUSTOM);

        private final MessageKey messageKey;

        Choice(MessageKey messageKey) {
            this.messageKey = messageKey;
        }

        MessageKey messageKey() {
            return messageKey;
        }

        ScriptPageLayout.Template template() {
            return this == CUSTOM ? null : ScriptPageLayout.Template.valueOf(name());
        }

        static Choice of(ScriptPageLayout.Template template) {
            return template == null ? CUSTOM : valueOf(template.name());
        }
    }

    private enum Side {
        TOP(MessageKey.PAGE_MARGIN_TOP),
        BOTTOM(MessageKey.PAGE_MARGIN_BOTTOM),
        LEFT(MessageKey.PAGE_MARGIN_LEFT),
        RIGHT(MessageKey.PAGE_MARGIN_RIGHT);

        private final MessageKey messageKey;

        Side(MessageKey messageKey) {
            this.messageKey = messageKey;
        }
    }

    /** The fields of one element. */
    private record ElementFields(Spinner<Double> left, Spinner<Double> right, Spinner<Double> before,
                                 Spinner<Double> after, ChoiceBox<ScriptPageLayout.Alignment> alignment) {

        ScriptPageLayout.Spacing spacing() {
            return new ScriptPageLayout.Spacing(points(left), points(right), points(before), points(after),
                    alignment.getValue());
        }

        void show(ScriptPageLayout.Spacing spacing) {
            set(left, spacing.left());
            set(right, spacing.right());
            set(before, spacing.before());
            set(after, spacing.after());
            alignment.setValue(spacing.alignment());
        }
    }

    /** Where the number of an element stands: in which margin, how far from the text column. */
    private record NumberFields(ChoiceBox<ScriptPageLayout.NumberSide> side, Spinner<Double> gap) {

        ScriptPageLayout.NumberPlace place() {
            return new ScriptPageLayout.NumberPlace(side.getValue(), points(gap));
        }

        void show(ScriptPageLayout.NumberPlace place) {
            side.setValue(place.side());
            set(gap, place.gap());
        }
    }

    /** A choice for a place of header or footer: what it holds, or nothing (null). */
    private record HeaderChoice(ScriptPageLayout.HeaderFooter.Field field) {

        static List<HeaderChoice> all() {
            List<HeaderChoice> all = new ArrayList<>();
            all.add(new HeaderChoice(null));
            for (ScriptPageLayout.HeaderFooter.Field field : ScriptPageLayout.HeaderFooter.Field.values()) {
                all.add(new HeaderChoice(field));
            }
            return all;
        }

        MessageKey messageKey() {
            if (field == null) {
                return MessageKey.PAGE_HEADER_EMPTY;
            }
            return switch (field) {
                case TITLE -> MessageKey.PAGE_HEADER_TITLE;
                case AUTHOR -> MessageKey.PAGE_HEADER_AUTHOR;
                case SOURCE -> MessageKey.PAGE_HEADER_SOURCE;
                case DRAFT_DATE -> MessageKey.PAGE_HEADER_DRAFT_DATE;
                case REVISION -> MessageKey.PAGE_HEADER_REVISION;
                case COPYRIGHT -> MessageKey.PAGE_HEADER_COPYRIGHT;
                case FILE_NAME -> MessageKey.PAGE_HEADER_FILE_NAME;
                case PAGE_NUMBER -> MessageKey.PAGE_HEADER_PAGE_NUMBER;
            };
        }
    }

    /** The row of a type of a parser extension: its fields and the button that takes the user's spacing away. */
    private record CustomRow(CustomLineType type, ElementFields fields, Button useDefault) {
    }

    private final GridPane node = new GridPane();
    private final ChoiceBox<ScriptPageLayout.Paper> paper =
            new ChoiceBox<>(FXCollections.observableArrayList(ScriptPageLayout.Paper.values()));
    private final ChoiceBox<Choice> template = new ChoiceBox<>(FXCollections.observableArrayList(Choice.values()));
    private final Map<Side, Spinner<Double>> margins = new EnumMap<>(Side.class);
    private final Map<LineType, ElementFields> elements = new EnumMap<>(LineType.class);
    /** The places of the numbers of the elements of {@link ScriptPageLayout#NUMBERED}. */
    private final Map<LineType, NumberFields> numbers = new EnumMap<>(LineType.class);
    private final CheckBox headerPrinted = new CheckBox(Messages.get(MessageKey.PAGE_HEADER_PRINT));
    private final Spinner<Double> headerLineAbove = field(this::headerChanged, MAX_LINE_PT, STEP_LINE_PT);
    private final Spinner<Double> headerLineBelow = field(this::headerChanged, MAX_LINE_PT, STEP_LINE_PT);
    private final CheckBox headerBackground = new CheckBox(Messages.get(MessageKey.PAGE_HEADER_BACKGROUND_COLOUR));
    private final ColorPicker headerColour = new ColorPicker(Color.web("#e0e0e0"));
    /** Says when the top or the bottom margin is too small for header or footer; hidden otherwise. */
    private final Label headerTooHigh = new Label();
    /** What each place of header and footer holds. */
    private final Map<ScriptPageLayout.HeaderFooter.Place, ChoiceBox<HeaderChoice>> headerPlaces =
            new EnumMap<>(ScriptPageLayout.HeaderFooter.Place.class);
    /** By the ids of the types, in the order they are shown. */
    private final Map<String, CustomRow> customRows = new LinkedHashMap<>();
    /** What the group of the parser extensions and the note below it put into {@link #node}. */
    private final List<Node> customNodes = new ArrayList<>();
    /** The first row of {@link #node} below the built-in elements. */
    private final int customStart;
    private final Registration extensionsListener;
    private PageSetup setup;
    /** While the fields are filled in from {@link #setup}: their changes are not the user's. */
    private boolean filling;

    /**
     * @param current    the page setup in use
     * @param extensions the parser extensions whose types of lines get a group of their own
     */
    PageEditor(PageSetup current, ParserExtensions extensions) {
        this.setup = current;
        node.setHgap(GAP);
        node.setVgap(GAP);
        node.setPadding(new Insets(GAP));
        paper.setConverter(names(PageEditor::messageKey));
        template.setConverter(names(Choice::messageKey));

        int row = 0;
        node.add(new Label(Messages.get(MessageKey.PAGE_PAPER)), 0, row);
        node.add(paper, 1, row++, 2, 1);
        node.add(new Label(Messages.get(MessageKey.PAGE_TEMPLATE)), 0, row);
        node.add(template, 1, row++, 3, 1);

        Label marginSection = DialogParts.spacedAbove(DialogParts.section(MessageKey.PAGE_MARGINS));
        node.add(marginSection, 0, row++, 6, 1);
        int column = 1;
        for (Side side : SIDES) { // it places rows and columns
            node.add(new Label(Messages.get(side.messageKey)), column, row);
            Spinner<Double> field = field();
            margins.put(side, field);
            node.add(field, column++, row + 1);
        }
        row += 2;
        row = addHeader(row);

        Label elementSection = DialogParts.spacedAbove(DialogParts.section(MessageKey.PAGE_ELEMENTS));
        node.add(elementSection, 0, row++, 8, 1);
        column = 1;
        for (MessageKey heading : COLUMNS) { // it places rows and columns
            node.add(new Label(Messages.get(heading)), column++, row);
        }
        Label numberHeading = new Label(Messages.get(MessageKey.PAGE_COLUMN_NUMBER));
        numberHeading.setTooltip(new Tooltip(Messages.get(MessageKey.PAGE_COLUMN_NUMBER_TIP)));
        node.add(numberHeading, column++, row);
        Label gapHeading = new Label(Messages.get(MessageKey.PAGE_COLUMN_NUMBER_GAP));
        gapHeading.setTooltip(new Tooltip(Messages.get(MessageKey.PAGE_COLUMN_NUMBER_GAP_TIP)));
        node.add(gapHeading, column, row);
        row++;
        for (Element element : ORDER) { // it places rows and columns
            LineType type = element.type();
            ElementFields fields = fields(this::valuesChanged);
            elements.put(type, fields);
            node.add(new Label(Messages.get(element.messageKey())), 0, row);
            node.add(fields.left(), 1, row);
            node.add(fields.right(), 2, row);
            node.add(fields.before(), 3, row);
            node.add(fields.after(), 4, row);
            node.add(fields.alignment(), 5, row);
            if (ScriptPageLayout.NUMBERED.contains(type)) {
                ChoiceBox<ScriptPageLayout.NumberSide> side =
                        new ChoiceBox<>(FXCollections.observableArrayList(ScriptPageLayout.NumberSide.values()));
                side.setConverter(names(PageEditor::messageKey));
                side.valueProperty().addListener((observable, oldValue, value) -> valuesChanged());
                NumberFields number = new NumberFields(side, field());
                numbers.put(type, number);
                node.add(number.side(), 6, row);
                node.add(number.gap(), 7, row);
            }
            row++;
        }
        customStart = row;
        showCustomTypes(types(extensions));
        extensionsListener = extensions.onChange(() -> Platform.runLater(() -> showCustomTypes(types(extensions))));

        fill();
        paper.valueProperty().addListener((observable, oldPaper, newPaper) -> {
            if (!filling && newPaper != null) {
                setup = setup.withPaper(newPaper);
                fill();
            }
        });
        template.valueProperty().addListener((observable, oldChoice, choice) -> {
            if (filling || choice == null) {
                return;
            }
            setup = choice == Choice.CUSTOM ? new PageSetup(null, setup.layout())
                    : setup.withTemplate(choice.template());
            fill();
        });
    }

    /** Puts the group of header and footer into {@link #node} from {@code row} on; gives the row below it. */
    private int addHeader(int row) {
        node.add(DialogParts.spacedAbove(DialogParts.section(MessageKey.PAGE_HEADER)), 0, row++, 6, 1);
        headerPrinted.setMnemonicParsing(false);
        node.add(headerPrinted, 1, row++, 6, 1);
        node.add(new Label(Messages.get(MessageKey.PAGE_HEADER_LINE_ABOVE)), 1, row);
        node.add(new Label(Messages.get(MessageKey.PAGE_HEADER_LINE_BELOW)), 2, row);
        node.add(new Label(Messages.get(MessageKey.PAGE_HEADER_BACKGROUND)), 3, row);
        node.add(headerLineAbove, 1, row + 1);
        node.add(headerLineBelow, 2, row + 1);
        headerColour.getStyleClass().add(ColorPicker.STYLE_CLASS_BUTTON);
        headerColour.setStyle("-fx-color-label-visible: false;");
        HBox background = new HBox(GAP, headerBackground, headerColour);
        background.setAlignment(Pos.CENTER_LEFT);
        node.add(background, 3, row + 1, 3, 1);
        row += 2;
        node.add(headerPlaces(), 1, row++, 6, 1);
        headerTooHigh.getStyleClass().add("install-warning");
        headerTooHigh.setWrapText(true);
        headerTooHigh.managedProperty().bind(headerTooHigh.visibleProperty());
        node.add(headerTooHigh, 1, row++, 6, 1);
        headerPrinted.selectedProperty().addListener((observable, before, selected) -> headerChanged());
        headerBackground.selectedProperty().addListener((observable, before, selected) -> headerChanged());
        headerColour.valueProperty().addListener((observable, before, colour) -> headerChanged());
        return row;
    }

    /** The places of header and footer, three each, each a choice of what it holds. */
    private GridPane headerPlaces() {
        GridPane places = new GridPane();
        places.setHgap(GAP);
        places.setVgap(GAP);
        places.add(new Label(Messages.get(MessageKey.PAGE_HEADER_CONTENT)), 0, 0);
        places.add(new Label(Messages.get(MessageKey.PAGE_HEADER_LEFT)), 1, 0);
        places.add(new Label(Messages.get(MessageKey.PAGE_HEADER_CENTER)), 2, 0);
        places.add(new Label(Messages.get(MessageKey.PAGE_HEADER_RIGHT)), 3, 0);
        places.add(new Label(Messages.get(MessageKey.PAGE_HEADER_BAR_HEADER)), 0, 1);
        places.add(new Label(Messages.get(MessageKey.PAGE_HEADER_BAR_FOOTER)), 0, 2);
        for (ScriptPageLayout.HeaderFooter.Place place : ScriptPageLayout.HeaderFooter.Place.values()) {
            ChoiceBox<HeaderChoice> choice = new ChoiceBox<>(FXCollections.observableArrayList(HeaderChoice.all()));
            choice.setConverter(names(HeaderChoice::messageKey));
            choice.valueProperty().addListener((observable, before, value) -> headerChanged());
            headerPlaces.put(place, choice);
            places.add(choice, PdfHeaderFooter.column(place) + 1, PdfHeaderFooter.bar(place).ordinal() + 1);
        }
        return places;
    }

    Node node() {
        ScrollPane scroll = new ScrollPane(node);
        scroll.setFitToWidth(true);
        return scroll;
    }

    /** The page setup as set here. */
    PageSetup pageSetup() {
        return setup;
    }

    /** Stops following the parser extensions; when the dialog is closed. */
    void close() {
        extensionsListener.close();
    }

    private static List<CustomLineType> types(ParserExtensions extensions) {
        return extensions.customTypes().stream().map(CustomTypeLook::type).toList();
    }

    /**
     * Puts the group of {@code types} below the built-in elements, in place of the one shown before, and the note
     * below it; without types only the note. A type keeps the spacing the user gave it, also while it is not shown.
     */
    private void showCustomTypes(List<CustomLineType> types) {
        node.getChildren().removeAll(customNodes);
        customNodes.clear();
        customRows.clear();
        int row = customStart;
        if (!types.isEmpty()) {
            addCustom(DialogParts.spacedAbove(DialogParts.section(MessageKey.PAGE_PLUGIN_ELEMENTS)), 0, row++, 7);
            int column = 1;
            for (MessageKey heading : COLUMNS) { // it places rows and columns
                addCustom(new Label(Messages.get(heading)), column++, row, 1);
            }
            row++;
            for (CustomLineType type : types) { // it places rows and columns
                ElementFields fields = fields(() -> customValuesChanged(type.id()));
                Button useDefault = new Button(Messages.get(MessageKey.PAGE_CUSTOM_DEFAULT));
                useDefault.setTooltip(new Tooltip(Messages.get(MessageKey.PAGE_CUSTOM_DEFAULT_TOOLTIP)));
                useDefault.setOnAction(event -> useDefault(type.id()));
                customRows.put(type.id(), new CustomRow(type, fields, useDefault));
                Label name = new Label(type.name());
                name.setTooltip(new Tooltip(type.id()));
                addCustom(name, 0, row, 1);
                addCustom(fields.left(), 1, row, 1);
                addCustom(fields.right(), 2, row, 1);
                addCustom(fields.before(), 3, row, 1);
                addCustom(fields.after(), 4, row, 1);
                addCustom(fields.alignment(), 5, row, 1);
                addCustom(useDefault, 6, row++, 1);
            }
        }
        addCustom(DialogParts.spacedAbove(DialogParts.note(MessageKey.PAGE_NOTE)), 0, row, 7);
        fillCustomTypes();
    }

    private void addCustom(Node child, int column, int row, int columnSpan) {
        node.add(child, column, row, columnSpan, 1);
        customNodes.add(child);
    }

    /** Shows {@link #setup} in all fields. */
    private void fill() {
        filling = true;
        try {
            ScriptPageLayout layout = setup.layout();
            paper.setValue(layout.paper());
            template.setValue(Choice.of(setup.template()));
            ScriptPageLayout.Margins m = layout.margins();
            set(margins.get(Side.TOP), m.top());
            set(margins.get(Side.BOTTOM), m.bottom());
            set(margins.get(Side.LEFT), m.left());
            set(margins.get(Side.RIGHT), m.right());
            elements.forEach((type, fields) -> fields.show(layout.spacing(type)));
            numbers.forEach((type, fields) -> fields.show(layout.numberPlace(type)));
            ScriptPageLayout.HeaderFooter header = layout.headerFooter();
            headerPrinted.setSelected(header.printed());
            headerLineAbove.getValueFactory().setValue((double) header.lineAbove());
            headerLineBelow.getValueFactory().setValue((double) header.lineBelow());
            headerBackground.setSelected(header.background() != null);
            if (header.background() != null) {
                headerColour.setValue(FxRgb.toFx(header.background()));
            }
            headerPlaces.forEach((place, choice) -> choice.setValue(new HeaderChoice(header.fields().get(place))));
        } finally {
            filling = false;
        }
        fillCustomTypes();
        showHeaderState();
    }

    /** A value of header and footer was changed by the user; the template stays. */
    private void headerChanged() {
        if (filling) {
            return;
        }
        Color colour = headerColour.getValue();
        Rgb background = !headerBackground.isSelected() || colour == null ? null : FxRgb.of(colour);
        Map<ScriptPageLayout.HeaderFooter.Place, ScriptPageLayout.HeaderFooter.Field> fields =
                new EnumMap<>(ScriptPageLayout.HeaderFooter.Place.class);
        headerPlaces.forEach((place, choice) -> {
            if (choice.getValue() != null && choice.getValue().field() != null) {
                fields.put(place, choice.getValue().field());
            }
        });
        setup = setup.withHeaderFooter(new ScriptPageLayout.HeaderFooter(headerPrinted.isSelected(),
                headerLineAbove.getValue().floatValue(), headerLineBelow.getValue().floatValue(), background, fields));
        showHeaderState();
    }

    /**
     * Enables the fields and places of header and footer only while they are printed, the colour only with a
     * background, and shows the note when the top margin is too small for the header or the bottom margin for the
     * footer.
     */
    private void showHeaderState() {
        ScriptPageLayout layout = setup.layout();
        boolean printed = layout.headerFooter().printed();
        headerLineAbove.setDisable(!printed);
        headerLineBelow.setDisable(!printed);
        headerBackground.setDisable(!printed);
        headerColour.setDisable(!printed || !headerBackground.isSelected());
        headerPlaces.values().forEach(choice -> choice.setDisable(!printed));
        String needed = String.format(Messages.locale(), "%.1f",
                Math.ceil(PageSetup.toMm(PdfHeaderFooter.space(layout.headerFooter())) * 10) / 10);
        List<String> notes = new ArrayList<>();
        if (layout.headerTooHigh()) {
            notes.add(Messages.get(MessageKey.PAGE_HEADER_TOO_HIGH, needed));
        }
        if (layout.footerTooHigh()) {
            notes.add(Messages.get(MessageKey.PAGE_FOOTER_TOO_HIGH, needed));
        }
        headerTooHigh.setVisible(!notes.isEmpty());
        headerTooHigh.setText(String.join("\n", notes));
    }

    /**
     * Shows in the rows of the types of parser extensions the spacing that counts for each; "Default" can be used
     * only for a type that has a spacing of the user's.
     */
    private void fillCustomTypes() {
        boolean wasFilling = filling;
        filling = true;
        try {
            ScriptPageLayout layout = setup.layout();
            customRows.forEach((id, row) -> {
                row.fields().show(PageSetup.spacing(layout, row.type()));
                row.useDefault().setDisable(!layout.customSpacings().containsKey(id));
            });
        } finally {
            filling = wasFilling;
        }
    }

    /** A value was changed by the user: the values are the user's own now. */
    private void valuesChanged() {
        if (filling) {
            return;
        }
        ScriptPageLayout layout = setup.layout().withMargins(new ScriptPageLayout.Margins(points(margins.get(Side.TOP)),
                points(margins.get(Side.RIGHT)), points(margins.get(Side.BOTTOM)), points(margins.get(Side.LEFT))));
        for (Map.Entry<LineType, ElementFields> entry : elements.entrySet()) { // each step builds on the layout before
            layout = layout.withSpacing(entry.getKey(), entry.getValue().spacing());
        }
        for (Map.Entry<LineType, NumberFields> entry : numbers.entrySet()) { // each step builds on the layout before
            layout = layout.withNumberPlace(entry.getKey(), entry.getValue().place());
        }
        setup = new PageSetup(null, layout);
        filling = true;
        try {
            template.setValue(Choice.CUSTOM);
        } finally {
            filling = false;
        }
        showHeaderState(); // the top or the bottom margin may have changed
        // a type without a spacing of its own may be spaced as action
        fillCustomTypes();
    }

    /** A value of the type of a parser extension with the id {@code typeId} was changed by the user. */
    private void customValuesChanged(String typeId) {
        if (filling) {
            return;
        }
        CustomRow row = customRows.get(typeId);
        setup = setup.withCustomSpacing(typeId, row.fields().spacing());
        row.useDefault().setDisable(false);
    }

    /** The type with the id {@code typeId} is spaced again as its parser extension says. */
    private void useDefault(String typeId) {
        setup = setup.withCustomSpacing(typeId, null);
        fillCustomTypes();
    }

    /** The fields of one element; {@code changed} is called when the user changes one of them. */
    private ElementFields fields(Runnable changed) {
        ChoiceBox<ScriptPageLayout.Alignment> alignment =
                new ChoiceBox<>(FXCollections.observableArrayList(ScriptPageLayout.Alignment.values()));
        alignment.setConverter(names(PageEditor::messageKey));
        alignment.valueProperty().addListener((observable, oldValue, value) -> changed.run());
        return new ElementFields(field(changed), field(changed), field(changed), field(changed), alignment);
    }

    private Spinner<Double> field() {
        return field(this::valuesChanged);
    }

    private Spinner<Double> field(Runnable changed) {
        return field(changed, MAX_MM, STEP_MM);
    }

    /** A field for a value from 0 to {@code max}; {@code changed} is called when the user changes it. */
    private Spinner<Double> field(Runnable changed, double max, double step) {
        Spinner<Double> field = new Spinner<>(new SpinnerValueFactory.DoubleSpinnerValueFactory(0, max, 0, step));
        field.setEditable(true);
        field.setPrefWidth(FIELD_WIDTH);
        field.valueProperty().addListener((observable, oldValue, value) -> changed.run());
        // a typed value counts at once, not only after Enter: OK may come next
        field.getEditor().textProperty().addListener((observable, oldText, text) -> {
            if (filling) {
                return;
            }
            try {
                Double typed = field.getValueFactory().getConverter().fromString(text);
                if (typed != null && typed >= 0 && typed <= max) {
                    field.getValueFactory().setValue(typed);
                }
            } catch (RuntimeException e) {
                // not a number (yet): the last value stays
            }
        });
        return field;
    }

    private static void set(Spinner<Double> field, float points) {
        field.getValueFactory().setValue(Math.round(PageSetup.toMm(points) * 100) / 100.0);
    }

    private static float points(Spinner<Double> field) {
        return PageSetup.toPoints(field.getValue());
    }


    private static MessageKey messageKey(ScriptPageLayout.Paper paper) {
        return switch (paper) {
            case LETTER -> MessageKey.PAGE_PAPER_LETTER;
            case A4 -> MessageKey.PAGE_PAPER_A4;
            case LEGAL -> MessageKey.PAGE_PAPER_LEGAL;
            case A5 -> MessageKey.PAGE_PAPER_A5;
        };
    }

    private static MessageKey messageKey(ScriptPageLayout.Alignment alignment) {
        return switch (alignment) {
            case LEFT -> MessageKey.PAGE_ALIGN_LEFT;
            case CENTER -> MessageKey.PAGE_ALIGN_CENTER;
            case RIGHT -> MessageKey.PAGE_ALIGN_RIGHT;
        };
    }

    private static MessageKey messageKey(ScriptPageLayout.NumberSide side) {
        return switch (side) {
            case LEFT -> MessageKey.PAGE_NUMBER_LEFT;
            case RIGHT -> MessageKey.PAGE_NUMBER_RIGHT;
            case BOTH -> MessageKey.PAGE_NUMBER_BOTH;
        };
    }

    private static <T> StringConverter<T> names(Function<T, MessageKey> key) {
        return new StringConverter<>() {
            @Override
            public String toString(T value) {
                return value == null ? "" : Messages.get(key.apply(value));
            }

            @Override
            public T fromString(String text) {
                throw new UnsupportedOperationException("The choice box is not editable");
            }
        };
    }
}
