package at.hsol.fountainizer.plugin.component;

import at.hsol.fountainizer.plugin.Variable;

import java.util.Objects;

/**
 * A box with a check mark and a text (spec 7.8), for a choice of yes or no. It shows {@code on} and writes every click
 * into it; a setting, for example, is a variable (spec 8.8).
 */
public final class Checkbox implements Component {

    private final String text;
    private final Variable<Boolean> on;

    private Checkbox(String text, Variable<Boolean> on) {
        this.text = text;
        this.on = on;
    }

    public static Checkbox of(String text, Variable<Boolean> on) {
        return new Checkbox(Objects.requireNonNull(text), Objects.requireNonNull(on));
    }

    public String text() {
        return text;
    }

    /** Whether it is on; null counts as off. */
    public Variable<Boolean> on() {
        return on;
    }
}
