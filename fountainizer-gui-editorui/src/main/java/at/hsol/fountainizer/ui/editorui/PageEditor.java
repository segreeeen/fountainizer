package at.hsol.fountainizer.ui.editorui;

import at.hsol.fountainizer.core.api.types.LineType;
import at.hsol.fountainizer.core.api.types.PageLayout;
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
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

/**
 * The tab "Page" of the settings (spec, 4.14): paper, template, and every margin and spacing in mm.
 * <ul>
 *   <li>Choosing a template fills in its values; choosing other paper lays the template out for it anew.</li>
 *   <li>Changing a value makes the values the user's own ("Own"); other paper keeps them.</li>
 * </ul>
 * Nothing is used before the dialog is confirmed: the result is {@link #pageSetup()}.
 */
final class PageEditor {

    private static final double GAP = 8;
    private static final double SECTION_GAP = 16;
    private static final double FIELD_WIDTH = 85;
    private static final double MAX_MM = 300;
    private static final double STEP_MM = 0.5;
    private static final List<Side> SIDES = List.of(Side.TOP, Side.BOTTOM, Side.LEFT, Side.RIGHT);
    /** In the order of a script, not of {@link LineType}. */
    private static final List<LineType> ORDER = List.of(LineType.HEADING, LineType.ACTION, LineType.CHARACTER,
            LineType.PARENTHETICAL, LineType.DIALOGUE, LineType.TRANSITION, LineType.CENTERED, LineType.LYRICS);

    /** A template, or the user's own values. */
    private enum Choice {
        FOUNTAINIZER, HOLLYWOOD, CUSTOM;

        PageLayout.Template template() {
            return this == CUSTOM ? null : PageLayout.Template.valueOf(name());
        }

        static Choice of(PageLayout.Template template) {
            return template == null ? CUSTOM : valueOf(template.name());
        }
    }

    private enum Side { TOP, BOTTOM, LEFT, RIGHT }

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
        paper.setConverter(names(value -> "page.paper." + value.name().toLowerCase(Locale.ROOT)));
        template.setConverter(names(value -> "page.template." + value.name().toLowerCase(Locale.ROOT)));

        int row = 0;
        node.add(new Label(Messages.get("page.paper")), 0, row);
        node.add(paper, 1, row++, 2, 1);
        node.add(new Label(Messages.get("page.template")), 0, row);
        node.add(template, 1, row++, 3, 1);

        Label marginSection = section("page.margins");
        GridPane.setMargin(marginSection, new Insets(SECTION_GAP, 0, 0, 0));
        node.add(marginSection, 0, row++, 6, 1);
        int column = 1;
        for (Side side : SIDES) {
            node.add(new Label(Messages.get("page.margin." + side.name().toLowerCase(Locale.ROOT))), column, row);
            Spinner<Double> field = field();
            margins.put(side, field);
            node.add(field, column++, row + 1);
        }
        row += 2;

        Label elementSection = section("page.elements");
        GridPane.setMargin(elementSection, new Insets(SECTION_GAP, 0, 0, 0));
        node.add(elementSection, 0, row++, 6, 1);
        column = 1;
        for (String heading : List.of("left", "right", "before", "after", "align")) {
            node.add(new Label(Messages.get("page.column." + heading)), column++, row);
        }
        row++;
        for (LineType type : ORDER) {
            ChoiceBox<PageLayout.Alignment> alignment =
                    new ChoiceBox<>(FXCollections.observableArrayList(PageLayout.Alignment.values()));
            alignment.setConverter(names(value -> "page.align." + value.name().toLowerCase(Locale.ROOT)));
            alignment.valueProperty().addListener((observable, oldValue, value) -> valuesChanged());
            ElementFields fields = new ElementFields(field(), field(), field(), field(), alignment);
            elements.put(type, fields);
            node.add(new Label(Messages.get("page.element." + PageSetup.name(type))), 0, row);
            node.add(fields.left(), 1, row);
            node.add(fields.right(), 2, row);
            node.add(fields.before(), 3, row);
            node.add(fields.after(), 4, row);
            node.add(alignment, 5, row++);
        }
        Label note = new Label(Messages.get("page.note"));
        note.getStyleClass().add("settings-note");
        note.setWrapText(true);
        GridPane.setMargin(note, new Insets(SECTION_GAP, 0, 0, 0));
        node.add(note, 0, row, 6, 1);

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
        for (Map.Entry<LineType, ElementFields> entry : elements.entrySet()) {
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

    private static Label section(String key) {
        Label label = new Label(Messages.get(key));
        label.getStyleClass().add("settings-section");
        return label;
    }

    private static <T> StringConverter<T> names(Function<T, String> key) {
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
