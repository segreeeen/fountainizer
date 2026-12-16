package at.felixb.fountainizer.core.api.parser.dialect;

import at.felixb.fountainizer.core.api.parser.Content;
import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.MetaData;
import at.felixb.fountainizer.core.api.parser.Note;

import java.util.List;
import java.util.Optional;

/**
 * What a dialect does during one parse. The parser asks it in this order: {@link #titlePlace} for the keys of the
 * title page; {@link #isTransition} and {@link #isCharacter} while it gives a line of the body its type, then
 * {@link #lineRead} for that line; {@link #bodyRead} once the body is read, before the result processors of parser
 * extensions, for the metadata; and {@link #finish} at the very end, for the numbers.
 */
public interface Session {

    /**
     * Where the entries of the title page under {@code key} are printed, and in which order within that place. Not
     * asked for the keys of parser extensions, which say their place themselves. When empty, the parser's own place
     * for the key applies.
     *
     * @param key the key as the parser keeps it: in small letters, single spaces, another name of a key as that key
     */
    Optional<TitlePlace> titlePlace(String key);

    /**
     * Whether {@code line} is a transition. Asked only where Fountain looks for a transition, an empty line before
     * and after the line, and only when Fountain's own rules say it is none.
     */
    boolean isTransition(Line line);

    /**
     * Whether {@code line} is a character. Asked when the line is none of the kinds the parser checks first (heading,
     * lyrics, centered text, page break, transition) and is not forced with {@code @}; a line in capitals that ends
     * with a colon is never asked. When the session says no, Fountain's own rule decides.
     */
    boolean isCharacter(Line line);

    /**
     * Tells the session about a line of the body, in the order of the text, once the line has its type. Notes are not
     * passed. A character line comes with its names as written, definitions of abbreviations included
     * ({@code ROBERT = ROB = R}, {@code ROB (V.O.)}), without the marker of a dual dialogue; its text can be changed
     * through {@code edit}, the text of no other line. The parser then takes the definitions out of the text and
     * writes abbreviations as the full names. Every other line comes with its finished text.
     */
    void lineRead(Line line, CharacterEdit edit);

    /**
     * The body is read. The session gives the character lines their take numbers through {@code numbering} and
     * returns the metadata of the script: the result has them from now on, and the result processors of parser
     * extensions, which run next, see them and the take numbers. The metadata must follow what the processors change
     * in {@code content}: a line they give another type counts as that type.
     *
     * @param notes the notes of the body, as the parser found them
     */
    MetaData bodyRead(Content content, List<? extends Note> notes, Numbering numbering);

    /**
     * The parse is finished, the result processors of parser extensions included. The session gives the lines the
     * numbers printed beside them through {@code numbering}.
     */
    void finish(Content content, Numbering numbering);
}
