package at.hsol.fountainizer.core.api.parser.extension;

import java.util.Locale;
import java.util.Objects;

/**
 * A key of the title page an extension adds (plugin spec, 9.3 and 13.3), such as {@code Narrator:} in a radio play,
 * and where its value is printed. The title page may then also start with it. Its lines are in
 * {@code Content.getCustomTitlePageFields()}, and, if printed, among the built-in ones in
 * {@code Content.getTitlepageLines()}.
 * <p>
 * A built-in key of the same name wins over it, and of two extensions with the same key, the first by id.
 *
 * @param key   the key as written before the colon, such as {@code Narrator}; letters A to Z and spaces, at most 31
 *              characters, as the parser knows keys. Case does not count when it is found.
 * @param place where its value is printed
 */
public record TitlePageField(String key, Place place) {

    /** Where the value of a key is printed: at the places of the built-in keys, or not at all. */
    public enum Place {
        /** At the bottom left, as contact and notes. */
        LEFT,
        /** At the bottom right, as the draft date. */
        RIGHT,
        /** In the middle, under the title, as the authors. */
        CENTERED,
        /** Not printed; the editor still shows it. */
        HIDDEN
    }

    /**
     * @throws IllegalArgumentException if {@code key} has other characters than letters A to Z and spaces, does not
     *                                  start and end with a letter, or is longer than 31 characters
     */
    public TitlePageField {
        Objects.requireNonNull(key);
        Objects.requireNonNull(place);
        if (!key.matches("[A-Za-z]([A-Za-z ]{0,29}[A-Za-z])?")) {
            throw new IllegalArgumentException("A key of the title page has letters A to Z and spaces, starts and "
                    + "ends with a letter and has at most 31 characters: '" + key + "'");
        }
    }

    /** A key of the title page whose value is printed at {@code place}. */
    public static TitlePageField of(String key, Place place) {
        return new TitlePageField(key, place);
    }

    /** The key as the parser compares keys: lower case, with single spaces. */
    public String normalizedKey() {
        return key.replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }
}
