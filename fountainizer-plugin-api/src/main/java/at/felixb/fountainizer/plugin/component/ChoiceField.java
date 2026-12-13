package at.felixb.fountainizer.plugin.component;

import at.felixb.fountainizer.plugin.Value;
import at.felixb.fountainizer.plugin.Variable;

import java.util.List;
import java.util.Objects;

/**
 * A list that opens to choose one thing, such as a language or a microphone. The things are fixed, or
 * come from a {@link Value} that the field follows, such as the microphones plugged in now. It shows the
 * {@link Choice} whose value {@code chosen} has, and writes the value of the one chosen into it.
 */
public final class ChoiceField implements Component {

    private final Variable<String> chosen;
    private final Value<List<Choice>> choices;

    private ChoiceField(Variable<String> chosen, Value<List<Choice>> choices) {
        this.chosen = Objects.requireNonNull(chosen);
        this.choices = Objects.requireNonNull(choices);
    }

    /** A field to choose one of {@code choices}; it writes the value of the choice into {@code chosen}. */
    public static ChoiceField of(Variable<String> chosen, List<Choice> choices) {
        return new ChoiceField(chosen, Value.of(Components.listOf(choices)));
    }

    /**
     * A field to choose one of {@code choices}, which may change, such as the microphones that are connected; it
     * writes the value of the choice into {@code chosen}.
     */
    public static ChoiceField of(Variable<String> chosen, Value<List<Choice>> choices) {
        return new ChoiceField(chosen, choices);
    }

    /** The value of the thing chosen; if no choice has it, none is shown as chosen. */
    public Variable<String> chosen() {
        return chosen;
    }

    /** What can be chosen; null is shown as nothing to choose. */
    public Value<List<Choice>> choices() {
        return choices;
    }
}
