package at.felixb.fountainizer.plugin.component;

import java.util.Objects;

/**
 * One of the things to choose from in a {@link ChoiceField}: what is stored, such as {@code de}, and what is shown,
 * such as "Deutsch".
 */
public final class Choice {

    private final String value;
    private final String text;

    private Choice(String value, String text) {
        this.value = Objects.requireNonNull(value);
        this.text = Objects.requireNonNull(text);
    }

    /** A choice that writes {@code value} into the variable and shows {@code text}. */
    public static Choice of(String value, String text) {
        return new Choice(value, text);
    }

    /** What is written into the variable of the field. */
    public String value() {
        return value;
    }

    /** What the field shows. */
    public String text() {
        return text;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Choice choice && value.equals(choice.value) && text.equals(choice.text);
    }

    @Override
    public int hashCode() {
        return Objects.hash(value, text);
    }

    @Override
    public String toString() {
        return value + "=" + text;
    }
}
