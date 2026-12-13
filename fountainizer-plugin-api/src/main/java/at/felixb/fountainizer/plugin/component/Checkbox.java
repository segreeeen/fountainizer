package at.felixb.fountainizer.plugin.component;

import at.felixb.fountainizer.plugin.Variable;

import java.util.Objects;

/**
 * A box with a check mark and a text, for a choice of yes or no. It shows {@code on} and writes every click
 * into it; a setting, for example, is a variable.
 */
public final class Checkbox implements Component {

    private final String text;
    private final Variable<Boolean> on;

    private Checkbox(String text, Variable<Boolean> on) {
        this.text = text;
        this.on = on;
    }

    /** A checkbox with {@code text} next to it that follows {@code on} and sets it when clicked. */
    public static Checkbox of(String text, Variable<Boolean> on) {
        return new Checkbox(Objects.requireNonNull(text), Objects.requireNonNull(on));
    }

    /** The text next to the box. */
    public String text() {
        return text;
    }

    /** Whether it is on; null counts as off. */
    public Variable<Boolean> on() {
        return on;
    }
}
