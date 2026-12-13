package at.felixb.fountainizer.plugin.component;

import at.felixb.fountainizer.plugin.Variable;

import java.util.Objects;
import java.util.Optional;

/**
 * A field for one line of text. It shows {@code text} and writes every change into it as it is typed; the
 * plugin learns of it with {@code onChange}.
 */
public final class TextField implements Component {

    private final Variable<String> text;
    private final String prompt;

    private TextField(Variable<String> text, String prompt) {
        this.text = text;
        this.prompt = prompt;
    }

    /** A field for one line of text that follows {@code text} and sets it as the user types. */
    public static TextField of(Variable<String> text) {
        return new TextField(Objects.requireNonNull(text), null);
    }

    /** The same, with {@code prompt} shown pale in the field while it is empty, such as "Name". */
    public TextField withPrompt(String prompt) {
        return new TextField(text, Objects.requireNonNull(prompt));
    }

    /** The text; null is shown as an empty field. */
    public Variable<String> text() {
        return text;
    }

    /** What is shown pale while the field is empty, if anything. */
    public Optional<String> prompt() {
        return Optional.ofNullable(prompt);
    }
}
