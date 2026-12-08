package at.hsol.fountainizer.core.api.types;

import java.util.List;
import java.util.Objects;

/**
 * What the writer noted about a character, kept in the script in a block at its end ({@link CharacterDetailsBlock}).
 *
 * @param name       the name as it stands over the dialogues, without extension ("EDWARD")
 * @param gender     as written: {@code male}, {@code female}, {@code diverse}, {@code unknown} or own words; empty if
 *                   not given
 * @param traits     one line, e.g. "storyteller, charming"; empty if not given
 * @param background any number of lines; empty if not given
 * @param other      lines of the entry the block does not know, kept as they are when it is written again
 */
public record CharacterDetails(String name, String gender, String traits, String background, List<String> other) {

    public static final String MALE = "male";
    public static final String FEMALE = "female";
    public static final String DIVERSE = "diverse";
    public static final String UNKNOWN = "unknown";

    public CharacterDetails {
        Objects.requireNonNull(name);
        gender = gender == null ? "" : gender.strip();
        traits = traits == null ? "" : traits.strip();
        background = background == null ? "" : background.strip();
        other = other == null ? List.of() : List.copyOf(other);
    }

    /** Nothing noted for {@code name}. */
    public static CharacterDetails empty(String name) {
        return new CharacterDetails(name, "", "", "", List.of());
    }

    /** Nothing noted: such an entry is not written. */
    public boolean isEmpty() {
        return gender.isEmpty() && traits.isEmpty() && background.isEmpty() && other.isEmpty();
    }

    public CharacterDetails withName(String newName) {
        return new CharacterDetails(newName, gender, traits, background, other);
    }

    public CharacterDetails withGender(String newGender) {
        return new CharacterDetails(name, newGender, traits, background, other);
    }

    public CharacterDetails withTraits(String newTraits) {
        return new CharacterDetails(name, gender, newTraits, background, other);
    }

    public CharacterDetails withBackground(String newBackground) {
        return new CharacterDetails(name, gender, traits, newBackground, other);
    }

    /**
     * These details with those of {@code merged} taken in: the gender stays, or is the other's if empty; traits and
     * background of the other are added after these (background an empty line apart).
     */
    public CharacterDetails mergedWith(CharacterDetails merged) {
        String newTraits = join(traits, merged.traits, ", ");
        String newBackground = join(background, merged.background, "\n\n");
        List<String> newOther = new java.util.ArrayList<>(other);
        newOther.addAll(merged.other);
        return new CharacterDetails(name, gender.isEmpty() ? merged.gender : gender, newTraits, newBackground,
                newOther);
    }

    private static String join(String first, String second, String between) {
        if (first.isEmpty()) {
            return second;
        }
        return second.isEmpty() ? first : first + between + second;
    }
}
