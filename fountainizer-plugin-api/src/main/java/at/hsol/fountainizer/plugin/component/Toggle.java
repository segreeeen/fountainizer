package at.hsol.fountainizer.plugin.component;

import at.hsol.fountainizer.plugin.Variable;

import java.util.Objects;

/**
 * A button that stays pressed in while it is on (spec 7.8), such as "listen". It shows {@code on} and writes every
 * click into it; a setting, for example, is a variable (spec 8.8).
 */
public final class Toggle implements Component {

    private final String text;
    private final Variable<Boolean> on;

    private Toggle(String text, Variable<Boolean> on) {
        this.text = text;
        this.on = on;
    }

    public static Toggle of(String text, Variable<Boolean> on) {
        return new Toggle(Objects.requireNonNull(text), Objects.requireNonNull(on));
    }

    public String text() {
        return text;
    }

    /** Whether it is on; null counts as off. */
    public Variable<Boolean> on() {
        return on;
    }
}
