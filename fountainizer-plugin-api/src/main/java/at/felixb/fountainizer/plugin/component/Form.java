package at.felixb.fountainizer.plugin.component;

import at.felixb.fountainizer.plugin.Variable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Fields with labels, one below the other, like the editor's own settings: the labels in a column at the
 * left, the fields in a column at the right. A form is a component like any other; a settings tab, a view and a
 * dialog show it alike. Any building block can be a field, with what it can have: {@code enabledWhen} and
 * {@code visibleWhen} go for its whole row, label included.
 *
 * <pre>{@code
 * Variable<Boolean> cloud = settings.booleanSetting("cloud", false);
 * Form.builder()
 *         .addHeading("Recognition")
 *         .add("Language", ChoiceField.of(settings.stringSetting("language", "de"), LANGUAGES))
 *         .addCheckbox("Use a cloud service", cloud)
 *         .add("API key", SecretField.of("apiKey").enabledWhen(cloud))
 *         .add(Button.of(downloadModel))
 *         .build();
 * }</pre>
 */
public final class Form implements Component {

    /** One row of a form. */
    public sealed interface FormRow permits Heading, Explanation, Field {
    }

    /** A heading over the rows that follow. */
    public record Heading(String text) implements FormRow {

        public Heading {
            Objects.requireNonNull(text);
        }
    }

    /** A text that explains, over the whole width, paler than the labels. */
    public record Explanation(String text) implements FormRow {

        public Explanation {
            Objects.requireNonNull(text);
        }
    }

    /**
     * A field with its label at the left; without a label, the field takes the whole width.
     *
     * @param label empty for a field over the whole width
     */
    public record Field(Optional<String> label, Component field) implements FormRow {

        public Field {
            Objects.requireNonNull(label);
            Objects.requireNonNull(field);
        }
    }

    private final List<FormRow> rows;

    private Form(List<FormRow> rows) {
        this.rows = rows;
    }

    /** Starts an empty form. */
    public static Builder builder() {
        return new Builder();
    }

    /** The rows, from top to bottom. */
    public List<FormRow> rows() {
        return rows;
    }

    /** Builds a {@link Form} row by row. */
    public static final class Builder {

        private final List<FormRow> rows = new ArrayList<>();

        private Builder() {
        }

        /** A heading over the rows that follow. */
        public Builder addHeading(String text) {
            rows.add(new Heading(text));
            return this;
        }

        /** A text that explains something, over the whole width. */
        public Builder addExplanation(String text) {
            rows.add(new Explanation(text));
            return this;
        }

        /** {@code field} with {@code label} at its left. */
        public Builder add(String label, Component field) {
            rows.add(new Field(Optional.of(Objects.requireNonNull(label)), field));
            return this;
        }

        /** {@code field} over the whole width, such as a button or a list. */
        public Builder add(Component field) {
            rows.add(new Field(Optional.empty(), field));
            return this;
        }

        /** A checkbox with its text, over the whole width: the most common row, so it has its own method. */
        public Builder addCheckbox(String text, Variable<Boolean> on) {
            rows.add(new Field(Optional.empty(), Checkbox.of(text, on)));
            return this;
        }

        /** The form with the rows added so far. */
        public Form build() {
            return new Form(List.copyOf(rows));
        }
    }
}
