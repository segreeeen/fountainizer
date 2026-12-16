package at.felixb.fountainizer.core.api.parser.extension;

/**
 * A key of the title page an extension adds, such as {@code Narrator:} in a radio play, and where its value is
 * printed. The title page may then also start with it. Its lines are in {@code Content.getCustomTitlePageFields()},
 * and, if printed, among the built-in ones in {@code Content.getTitlepageLines()}.
 * <p>
 * A built-in key of the same name wins over it, and of two extensions with the same key, the first by id. A parser
 * refuses a key that has other characters than letters A to Z and spaces, does not start and end with a letter, or is
 * longer than 31 characters.
 */
public interface TitlePageField {

    /** Where the value of a key is printed: at the places of the built-in keys, or not at all. */
    enum Place {
        /** At the bottom left, as contact and notes. */
        LEFT,
        /** At the bottom right, as the draft date. */
        RIGHT,
        /** In the middle, under the title, as the authors. */
        CENTERED,
        /** Not printed; the editor still shows it. */
        HIDDEN
    }

    /** The key as written before the colon, such as {@code Narrator}; case does not count when it is found. */
    String key();

    /** Where its value is printed. */
    Place place();
}
