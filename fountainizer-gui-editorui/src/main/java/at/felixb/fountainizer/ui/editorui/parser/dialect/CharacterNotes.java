package at.felixb.fountainizer.ui.editorui.parser.dialect;

import at.felixb.fountainizer.core.api.types.CharacterDetails;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * What the writer noted about a character, as it stands in the {@link FountainizerBlock}: values are stripped, and the
 * names it is not a typo of have no empty ones, no duplicates (regardless of case) and not the own name.
 *
 * @param name       the name as it stands over the dialogues, without extension ("EDWARD")
 * @param gender     as written: {@link #MALE}, {@link #FEMALE}, {@link #DIVERSE}, {@link #UNKNOWN} or own words;
 *                   empty if not given
 * @param traits     one line, e.g. "storyteller, charming"; empty if not given
 * @param background any number of lines; empty if not given
 * @param notTypoOf  names of other characters this name is not a typo of; none if not given
 * @param other      lines of the entry the block does not know, kept as they are when it is written again
 */
public record CharacterNotes(String name, String gender, String traits, String background, List<String> notTypoOf,
                             List<String> other) implements CharacterDetails {

    public static final String MALE = "male";
    public static final String FEMALE = "female";
    public static final String DIVERSE = "diverse";
    public static final String UNKNOWN = "unknown";

    public CharacterNotes {
        Objects.requireNonNull(name);
        gender = gender == null ? "" : gender.strip();
        traits = traits == null ? "" : traits.strip();
        background = background == null ? "" : background.strip();
        notTypoOf = notTypoOf == null ? List.of() : names(name, notTypoOf);
        other = other == null ? List.of() : List.copyOf(other);
    }

    /** Nothing noted for {@code name}. */
    public static CharacterNotes empty(String name) {
        return new CharacterNotes(name, "", "", "", List.of(), List.of());
    }

    /** {@code details} as an entry of the block, with its values cleaned up as described above. */
    public static CharacterNotes of(CharacterDetails details) {
        if (details instanceof CharacterNotes entry) {
            return entry;
        }
        return new CharacterNotes(details.name(), details.gender(), details.traits(), details.background(),
                details.notTypoOf(), details.other());
    }

    /** Nothing noted: such an entry is not written. */
    public boolean isEmpty() {
        return gender.isEmpty() && traits.isEmpty() && background.isEmpty() && notTypoOf.isEmpty()
                && other.isEmpty();
    }

    public CharacterNotes withName(String newName) {
        return new CharacterNotes(newName, gender, traits, background, notTypoOf, other);
    }

    public CharacterNotes withGender(String newGender) {
        return new CharacterNotes(name, newGender, traits, background, notTypoOf, other);
    }

    public CharacterNotes withTraits(String newTraits) {
        return new CharacterNotes(name, gender, newTraits, background, notTypoOf, other);
    }

    public CharacterNotes withBackground(String newBackground) {
        return new CharacterNotes(name, gender, traits, newBackground, notTypoOf, other);
    }

    public CharacterNotes withNotTypoOf(List<String> newNotTypoOf) {
        return new CharacterNotes(name, gender, traits, background, newNotTypoOf, other);
    }

    public CharacterNotes withOther(List<String> newOther) {
        return new CharacterNotes(name, gender, traits, background, notTypoOf, newOther);
    }

    /** {@code given} stripped, without empty ones, duplicates (regardless of case) and the own name. */
    private static List<String> names(String name, List<String> given) {
        Set<String> seen = new HashSet<>();
        seen.add(FountainizerBlock.key(name));
        List<String> result = new ArrayList<>();
        for (String n : given) {
            String stripped = n == null ? "" : n.strip();
            if (!stripped.isEmpty() && seen.add(FountainizerBlock.key(stripped))) {
                result.add(stripped);
            }
        }
        return List.copyOf(result);
    }
}
