package at.hsol.fountainizer.ui.editorui.text;

import at.hsol.fountainizer.core.api.types.LineType;
import at.hsol.fountainizer.ui.editorui.details.CharactersView;
import at.hsol.fountainizer.ui.editorui.text.CharacterRenaming;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Where a character's name stands, to rename it: only in character lines (spec, 4.35). */
class CharacterRenamingTest {

    private static List<String> found(String text, Map<Integer, LineType> types, String... names) {
        return CharacterRenaming.places(text, types, Set.of(names)).stream()
                .map(place -> text.substring(place.start(), place.end())).toList();
    }

    @Test
    void namesInCharacterLinesOnly() {
        String text = "Fountainizer: highlight Robert\n\nROBERT (V.O.)\nRobert is here.\n\n@Robert + ALICE^\nHi.\n\n"
                + "ROBERT = ROB\nYes.\n\nROB\nNo.\n";
        Map<Integer, LineType> types = Map.of(2, LineType.CHARACTER, 3, LineType.DIALOGUE, 5, LineType.CHARACTER,
                6, LineType.DIALOGUE, 8, LineType.CHARACTER, 9, LineType.DIALOGUE, 11, LineType.CHARACTER);

        assertEquals(List.of("Robert", "ROBERT", "Robert", "ROBERT"), found(text, types, "ROBERT"),
                "options, with extension, in a group, the full name of short names; not the dialogue, not ROB");
        assertEquals(List.of("ALICE"), found(text, types, "ALICE"), "the dual dialogue mark is not part of it");
    }

    @Test
    void cleanedNames() {
        assertEquals("Big Ed", CharacterRenaming.cleaned("  Big   Ed "));
        assertEquals("McCLANE", CharacterRenaming.cleaned("@McCLANE"));
        assertEquals("", CharacterRenaming.cleaned("   "));
    }

    @Test
    void aNameWithSmallLettersGetsAnAtInCharacterLines() {
        String text = "Fountainizer: highlight ROBERT\n\nROBERT\nHi.\n\n@ROBERT\nHo.\n";
        Map<Integer, LineType> types = Map.of(2, LineType.CHARACTER, 5, LineType.CHARACTER);

        List<String> replacements = CharacterRenaming.edits(text, types, Set.of("ROBERT"), "McRob").stream()
                .map(CharacterRenaming.Edit::replacement).toList();

        assertEquals(List.of("McRob", "@McRob", "McRob"), replacements, "not in the options, not twice");
    }

    @Test
    void aNameInCapitalsLosesTheAt() {
        String text = "@McRob (V.O.)\nHi.\n\nALICE + @McRob\nHo.\n";
        Map<Integer, LineType> types = Map.of(0, LineType.CHARACTER, 3, LineType.CHARACTER);

        StringBuilder renamed = new StringBuilder(text);
        List<CharacterRenaming.Edit> edits = CharacterRenaming.edits(text, types, Set.of("MCROB"), "ROBERT");
        for (int i = edits.size() - 1; i >= 0; i--) {
            renamed.replace(edits.get(i).start(), edits.get(i).end(), edits.get(i).replacement());
        }

        assertEquals("ROBERT (V.O.)\nHi.\n\nALICE + ROBERT\nHo.\n", renamed.toString());
    }

    @Test
    void gendersInTheLanguageOfTheEditor() {
        assertEquals("male", CharactersView.keptGender(CharactersView.shownGender("male")));
        assertEquals("female", CharactersView.keptGender("Female"));
        assertEquals("Mädchen", CharactersView.keptGender(" Mädchen "), "own words as typed");
    }
}
