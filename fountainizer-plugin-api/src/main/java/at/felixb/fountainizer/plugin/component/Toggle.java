package at.felixb.fountainizer.plugin.component;

import at.felixb.fountainizer.plugin.Variable;

import java.util.Objects;

/**
 * A button that stays pressed in while it is on, such as "listen". It shows {@code on} and writes every
 * click into it; a setting, for example, is a variable.
 */
public final class Toggle implements Component {

    private final String text;
    private final Variable<Boolean> on;

    private Toggle(String text, Variable<Boolean> on) {
        this.text = text;
        this.on = on;
    }

    /** A switch with {@code text} next to it that follows {@code on} and sets it when clicked. */
    public static Toggle of(String text, Variable<Boolean> on) {
        return new Toggle(Objects.requireNonNull(text), Objects.requireNonNull(on));
    }

    /** The text next to the switch. */
    public String text() {
        return text;
    }

    /** Whether it is on; null counts as off. */
    public Variable<Boolean> on() {
        return on;
    }
}
