package at.felixb.fountainizer.plugin.component;

import at.felixb.fountainizer.plugin.Variable;

import java.util.Objects;
import java.util.Optional;

/**
 * A field for text of several lines; long lines wrap. It shows {@code text} and writes every change into it
 * as it is typed; the plugin learns of it with {@code onChange}.
 */
public final class TextArea implements Component {

    private final Variable<String> text;
    private final String prompt;

    private TextArea(Variable<String> text, String prompt) {
        this.text = text;
        this.prompt = prompt;
    }

    /** A field for text of several lines that follows {@code text} and sets it as the user types. */
    public static TextArea of(Variable<String> text) {
        return new TextArea(Objects.requireNonNull(text), null);
    }

    /** The same, with {@code prompt} shown pale in the field while it is empty, such as "Name". */
    public TextArea withPrompt(String prompt) {
        return new TextArea(text, Objects.requireNonNull(prompt));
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
