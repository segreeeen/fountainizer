package at.felixb.fountainizer.core.api.types;

import java.util.List;

/**
 * What the writer noted about a character, kept in the script in a block at its end.
 */
public interface CharacterDetails {

    /** The name as it stands over the dialogues, without extension ("EDWARD"). */
    String name();

    /**
     * The gender as written: {@code male}, {@code female}, {@code diverse}, {@code unknown} or own words; empty if not
     * given.
     */
    String gender();

    /** One line, e.g. "storyteller, charming"; empty if not given. */
    String traits();

    /** Any number of lines; empty if not given. */
    String background();

    /**
     * Names of other characters this name is not a typo of: the editor no longer points out the similarity; none if
     * not given.
     */
    List<String> notTypoOf();

    /** Lines of the entry the block does not know, kept as they are when it is written again. */
    List<String> other();
}
