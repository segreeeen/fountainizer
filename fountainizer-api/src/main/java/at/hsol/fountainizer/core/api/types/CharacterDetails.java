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
 * @param notTypoOf  names of other characters this name is not a typo of: the editor no longer points out the
 *                   similarity (spec, 4.44, 6.12); none if not given
 * @param other      lines of the entry the block does not know, kept as they are when it is written again
 */
public record CharacterDetails(String name, String gender, String traits, String background, List<String> notTypoOf,
                               List<String> other) {

    public static final String MALE = "male";
    public static final String FEMALE = "female";
    public static final String DIVERSE = "diverse";
    public static final String UNKNOWN = "unknown";

    public CharacterDetails {
        Objects.requireNonNull(name);
        gender = gender == null ? "" : gender.strip();
        traits = traits == null ? "" : traits.strip();
        background = background == null ? "" : background.strip();
        notTypoOf = notTypoOf == null ? List.of() : names(name, notTypoOf);
        other = other == null ? List.of() : List.copyOf(other);
    }

    /** Nothing noted for {@code name}. */
    public static CharacterDetails empty(String name) {
        return new CharacterDetails(name, "", "", "", List.of(), List.of());
    }

    /** Nothing noted: such an entry is not written. */
    public boolean isEmpty() {
        return gender.isEmpty() && traits.isEmpty() && background.isEmpty() && notTypoOf.isEmpty()
                && other.isEmpty();
    }

    public CharacterDetails withName(String newName) {
        return new CharacterDetails(newName, gender, traits, background, notTypoOf, other);
    }

    public CharacterDetails withGender(String newGender) {
        return new CharacterDetails(name, newGender, traits, background, notTypoOf, other);
    }

    public CharacterDetails withTraits(String newTraits) {
        return new CharacterDetails(name, gender, newTraits, background, notTypoOf, other);
    }

    public CharacterDetails withBackground(String newBackground) {
        return new CharacterDetails(name, gender, traits, newBackground, notTypoOf, other);
    }

    public CharacterDetails withNotTypoOf(List<String> newNotTypoOf) {
        return new CharacterDetails(name, gender, traits, background, newNotTypoOf, other);
    }

    /** Whether {@code otherName} is one this name is not a typo of, without regard to case. */
    public boolean isNotTypoOf(String otherName) {
        String key = CharacterDetailsBlock.key(otherName);
        return notTypoOf.stream().anyMatch(n -> CharacterDetailsBlock.key(n).equals(key));
    }

    /**
     * These details with {@code oldName} in the names this is not a typo of replaced by {@code newName}; a name that
     * then means this character itself, or one already there, is left out.
     */
    public CharacterDetails withNotTypoOfRenamed(String oldName, String newName) {
        String oldKey = CharacterDetailsBlock.key(oldName);
        List<String> renamed = notTypoOf.stream()
                .map(n -> CharacterDetailsBlock.key(n).equals(oldKey) ? newName : n)
                .toList();
        return withNotTypoOf(renamed);
    }

    /**
     * These details with those of {@code merged} taken in: the gender stays, or is the other's if empty; traits and
     * background of the other are added after these (background an empty line apart); the names this is not a typo
     * of are joined, without the own name.
     */
    public CharacterDetails mergedWith(CharacterDetails merged) {
        String newTraits = join(traits, merged.traits, ", ");
        String newBackground = join(background, merged.background, "\n\n");
        List<String> newOther = new java.util.ArrayList<>(other);
        newOther.addAll(merged.other);
        List<String> newNotTypoOf = new java.util.ArrayList<>(notTypoOf);
        newNotTypoOf.addAll(merged.notTypoOf);
        return new CharacterDetails(name, gender.isEmpty() ? merged.gender : gender, newTraits, newBackground,
                newNotTypoOf, newOther);
    }

    /** {@code given} stripped, without empty ones, duplicates (regardless of case) and the own name. */
    private static List<String> names(String name, List<String> given) {
        java.util.Set<String> seen = new java.util.HashSet<>();
        seen.add(CharacterDetailsBlock.key(name));
        List<String> result = new java.util.ArrayList<>();
        for (String n : given) {
            String stripped = n == null ? "" : n.strip();
            if (!stripped.isEmpty() && seen.add(CharacterDetailsBlock.key(stripped))) {
                result.add(stripped);
            }
        }
        return List.copyOf(result);
    }

    private static String join(String first, String second, String between) {
        if (first.isEmpty()) {
            return second;
        }
        return second.isEmpty() ? first : first + between + second;
    }
}
