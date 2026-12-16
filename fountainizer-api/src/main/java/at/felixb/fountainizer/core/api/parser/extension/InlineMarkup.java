package at.felixb.fountainizer.core.api.parser.extension;

/**
 * Markup inside a line an extension adds, between an opening and a closing mark, such as {@code {{read slowly}}}. The
 * marks are not printed; the text between them is printed in its {@link Style}, and is a part of the line's
 * {@code StylizedText} of its own, with the id of the markup ({@code getMarkupId()}). It may be inside emphasis and
 * hold emphasis: {@code *{{x}}*} and {@code {{*x*}}} both work. Markup of extensions does not nest; where two could
 * start, the first by the id of their extensions wins. An opening mark without a closing one is text, as an unpaired
 * {@code *} is.
 * <p>
 * A parser refuses markup whose id has other characters than lower-case letters, digits, dots and hyphens, or with a
 * mark that is empty, has a line break or contains built-in markup ({@code *}, {@code _}, {@code [[}, {@code ]]},
 * {@code /*}).
 */
public interface InlineMarkup {

    /** How the text of a markup is printed. */
    enum Style {
        BOLD,
        ITALIC,
        UNDERLINED,
        /** In capitals. */
        UPPERCASE,
        /** Not printed at all; only the editor shows it, as it shows notes. */
        HIDDEN
    }

    /** Who it is: the id of its extension, a dot and a name, such as {@code at.example.radio.direction}. */
    String id();

    /** The opening mark. */
    String open();

    /** The closing mark. */
    String close();

    /** How the text between the marks is printed. */
    Style style();
}
