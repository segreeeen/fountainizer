package at.felixb.fountainizer.ui.editorui.details;

import at.felixb.fountainizer.ui.editorui.parser.dialect.CharacterNotes;
import at.felixb.fountainizer.ui.editorui.parser.dialect.FountainizerBlock;

import java.util.ArrayList;
import java.util.List;

/** What the editor does with the details of characters when they are merged or renamed. */
public final class CharacterEdits {

    private CharacterEdits() {
    }

    /**
     * The details of {@code kept} with those of {@code merged} taken in: the gender stays, or is the other's if empty;
     * traits and background of the other are added after these (background an empty line apart); the names it is not
     * a typo of are joined, without the own name.
     */
    public static CharacterNotes merged(CharacterNotes kept, CharacterNotes merged) {
        String traits = join(kept.traits(), merged.traits(), ", ");
        String background = join(kept.background(), merged.background(), "\n\n");
        List<String> other = new ArrayList<>(kept.other());
        other.addAll(merged.other());
        List<String> notTypoOf = new ArrayList<>(kept.notTypoOf());
        notTypoOf.addAll(merged.notTypoOf());
        return new CharacterNotes(kept.name(), kept.gender().isEmpty() ? merged.gender() : kept.gender(), traits,
                background, notTypoOf, other);
    }

    /**
     * {@code details} with {@code oldName} in the names it is not a typo of replaced by {@code newName}; a name that
     * then means the character itself, or one already there, is left out.
     */
    public static CharacterNotes withNotTypoOfRenamed(CharacterNotes details, String oldName, String newName) {
        String oldKey = FountainizerBlock.key(oldName);
        return details.withNotTypoOf(details.notTypoOf().stream()
                .map(name -> FountainizerBlock.key(name).equals(oldKey) ? newName : name)
                .toList());
    }

    /** Whether {@code otherName} is one of the names {@code details} is not a typo of, without regard to case. */
    public static boolean isNotTypoOf(CharacterNotes details, String otherName) {
        String key = FountainizerBlock.key(otherName);
        return details.notTypoOf().stream().anyMatch(name -> FountainizerBlock.key(name).equals(key));
    }

    private static String join(String first, String second, String between) {
        if (first.isEmpty()) {
            return second;
        }
        return second.isEmpty() ? first : first + between + second;
    }
}
