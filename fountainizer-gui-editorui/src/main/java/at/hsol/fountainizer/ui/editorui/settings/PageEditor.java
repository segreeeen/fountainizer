package at.hsol.fountainizer.ui.editorui.settings;

import at.hsol.fountainizer.core.api.types.LineType;
import at.hsol.fountainizer.core.api.types.PageLayout;
import at.hsol.fountainizer.ui.editorui.common.DialogParts;
import at.hsol.fountainizer.ui.editorui.common.MessageKey;
import at.hsol.fountainizer.ui.editorui.common.Messages;
import at.hsol.fountainizer.ui.editorui.settings.PageSetup;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.layout.GridPane;
import javafx.util.StringConverter;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import static at.hsol.fountainizer.ui.editorui.common.DialogParts.GAP;

/**
 * The tab "Page" of the settings (spec, 4.14): paper, template, and every margin and spacing in mm.
 * <ul>
 *   <li>Choosing a template fills in its values; choosing other paper lays the template out for it anew.</li>
 *   <li>Changing a value makes the values the user's own ("Own"); other paper keeps them.</li>
 * </ul>
 * Nothing is used before the dialog is confirmed: the result is {@link #pageSetup()}.
 */
final class PageEditor {

    private static final double FIELD_WIDTH = 85;
    private static final double MAX_MM = 300;
    private static final double STEP_MM = 0.5;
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

        PageLayout.Template template() {
            return this == CUSTOM ? null : PageLayout.Template.valueOf(name());
        }

        static Choice of(PageLayout.Template template) {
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
                                 Spinner<Double> after, ChoiceBox<PageLayout.Alignment> alignment) {
    }

    private final GridPane node = new GridPane();
    private final ChoiceBox<PageLayout.Paper> paper =
            new ChoiceBox<>(FXCollections.observableArrayList(PageLayout.Paper.values()));
    private final ChoiceBox<Choice> template = new ChoiceBox<>(FXCollections.observableArrayList(Choice.values()));
    private final Map<Side, Spinner<Double>> margins = new EnumMap<>(Side.class);
    private final Map<LineType, ElementFields> elements = new EnumMap<>(LineType.class);
    private PageSetup setup;
    /** While the fields are filled in from {@link #setup}: their changes are not the user's. */
    private boolean filling;

    PageEditor(PageSetup current) {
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

        Label elementSection = DialogParts.spacedAbove(DialogParts.section(MessageKey.PAGE_ELEMENTS));
        node.add(elementSection, 0, row++, 6, 1);
        column = 1;
        for (MessageKey heading : COLUMNS) { // it places rows and columns
            node.add(new Label(Messages.get(heading)), column++, row);
        }
        row++;
        for (Element element : ORDER) { // it places rows and columns
            LineType type = element.type();
            ChoiceBox<PageLayout.Alignment> alignment =
                    new ChoiceBox<>(FXCollections.observableArrayList(PageLayout.Alignment.values()));
            alignment.setConverter(names(PageEditor::messageKey));
            alignment.valueProperty().addListener((observable, oldValue, value) -> valuesChanged());
            ElementFields fields = new ElementFields(field(), field(), field(), field(), alignment);
            elements.put(type, fields);
            node.add(new Label(Messages.get(element.messageKey())), 0, row);
            node.add(fields.left(), 1, row);
            node.add(fields.right(), 2, row);
            node.add(fields.before(), 3, row);
            node.add(fields.after(), 4, row);
            node.add(alignment, 5, row++);
        }
        node.add(DialogParts.spacedAbove(DialogParts.note(MessageKey.PAGE_NOTE)), 0, row, 6, 1);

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
                    : PageSetup.of(choice.template(), setup.layout().paper());
            fill();
        });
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

    /** Shows {@link #setup} in all fields. */
    private void fill() {
        filling = true;
        try {
            PageLayout layout = setup.layout();
            paper.setValue(layout.paper());
            template.setValue(Choice.of(setup.template()));
            PageLayout.Margins m = layout.margins();
            set(margins.get(Side.TOP), m.top());
            set(margins.get(Side.BOTTOM), m.bottom());
            set(margins.get(Side.LEFT), m.left());
            set(margins.get(Side.RIGHT), m.right());
            elements.forEach((type, fields) -> {
                PageLayout.Spacing s = layout.spacing(type);
                set(fields.left(), s.left());
                set(fields.right(), s.right());
                set(fields.before(), s.before());
                set(fields.after(), s.after());
                fields.alignment().setValue(s.alignment());
            });
        } finally {
            filling = false;
        }
    }

    /** A value was changed by the user: the values are the user's own now. */
    private void valuesChanged() {
        if (filling) {
            return;
        }
        PageLayout layout = setup.layout().withMargins(new PageLayout.Margins(points(margins.get(Side.TOP)),
                points(margins.get(Side.RIGHT)), points(margins.get(Side.BOTTOM)), points(margins.get(Side.LEFT))));
        for (Map.Entry<LineType, ElementFields> entry : elements.entrySet()) { // each step builds on the layout before
            ElementFields f = entry.getValue();
            layout = layout.withSpacing(entry.getKey(), new PageLayout.Spacing(points(f.left()), points(f.right()),
                    points(f.before()), points(f.after()), f.alignment().getValue()));
        }
        setup = new PageSetup(null, layout);
        filling = true;
        try {
            template.setValue(Choice.CUSTOM);
        } finally {
            filling = false;
        }
    }

    private Spinner<Double> field() {
        Spinner<Double> field = new Spinner<>(new SpinnerValueFactory.DoubleSpinnerValueFactory(0, MAX_MM, 0,
                STEP_MM));
        field.setEditable(true);
        field.setPrefWidth(FIELD_WIDTH);
        field.valueProperty().addListener((observable, oldValue, value) -> valuesChanged());
        // a typed value counts at once, not only after Enter: OK may come next
        field.getEditor().textProperty().addListener((observable, oldText, text) -> {
            if (filling) {
                return;
            }
            try {
                Double typed = field.getValueFactory().getConverter().fromString(text);
                if (typed != null && typed >= 0 && typed <= MAX_MM) {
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


    private static MessageKey messageKey(PageLayout.Paper paper) {
        return switch (paper) {
            case LETTER -> MessageKey.PAGE_PAPER_LETTER;
            case A4 -> MessageKey.PAGE_PAPER_A4;
            case LEGAL -> MessageKey.PAGE_PAPER_LEGAL;
            case A5 -> MessageKey.PAGE_PAPER_A5;
        };
    }

    private static MessageKey messageKey(PageLayout.Alignment alignment) {
        return switch (alignment) {
            case LEFT -> MessageKey.PAGE_ALIGN_LEFT;
            case CENTER -> MessageKey.PAGE_ALIGN_CENTER;
            case RIGHT -> MessageKey.PAGE_ALIGN_RIGHT;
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
