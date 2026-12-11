package at.hsol.fountainizer.core.api.parser.extension;

import java.util.List;
import java.util.Objects;

/**
 * Markup inside a line an extension adds (plugin spec, 9.4 and 13.4), between an opening and a closing mark, such as
 * {@code {{read slowly}}}. The marks are not printed; the text between them is printed in its {@link Style}, and is a
 * part of the line's {@code StylizedText} of its own, with the id of the markup ({@code getMarkupId()}). It may be
 * inside emphasis and hold emphasis: {@code *{{x}}*} and {@code {{*x*}}} both work. Markup of extensions does not
 * nest; where two could start, the first by the id of their extensions wins. An opening mark without a closing one
 * is text, as an unpaired {@code *} is.
 *
 * @param id    who it is: the id of its extension, a dot and a name, such as {@code at.example.radio.direction}
 * @param open  the opening mark; it may not contain built-in markup ({@code *}, {@code _}, {@code [[}, {@code ]]},
 *              {@code /*})
 * @param close the closing mark, with the same rule
 * @param style how the text between the marks is printed
 */
public record InlineMarkup(String id, String open, String close, Style style) {

    /** How the text of a markup is printed. */
    public enum Style {
        BOLD,
        ITALIC,
        UNDERLINED,
        /** In capitals. */
        UPPERCASE,
        /** Not printed at all; only the editor shows it, as it shows notes. */
        HIDDEN
    }

    /** What the marks of a markup may not contain, as it is built-in markup. */
    private static final List<String> BUILT_IN = List.of("*", "_", "[[", "]]", "/*");

    /**
     * @throws IllegalArgumentException if {@code id} has other characters than lower-case letters, digits, dots and
     *                                  hyphens, or a mark is empty, has a line break or contains built-in markup
     */
    public InlineMarkup {
        Objects.requireNonNull(id);
        Objects.requireNonNull(style);
        if (!id.matches("[a-z0-9.\\-]+")) {
            throw new IllegalArgumentException(
                    "The id of a markup may only have lower-case letters, digits, dots and hyphens: '" + id + "'");
        }
        checkMark(id, open);
        checkMark(id, close);
    }

    private static void checkMark(String id, String mark) {
        Objects.requireNonNull(mark);
        if (mark.isEmpty() || mark.contains("\n") || mark.contains("\r")) {
            throw new IllegalArgumentException("A mark of the markup " + id + " is empty or has a line break");
        }
        for (String builtIn : BUILT_IN) {
            if (mark.contains(builtIn)) {
                throw new IllegalArgumentException("A mark of the markup " + id + " contains " + builtIn
                        + ", which is built-in markup: '" + mark + "'");
            }
        }
    }

    /** Markup with {@code id} between {@code open} and {@code close}, printed in {@code style}. */
    public static InlineMarkup of(String id, String open, String close, Style style) {
        return new InlineMarkup(id, open, close, style);
    }
}
