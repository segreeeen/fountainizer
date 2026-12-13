package at.felixb.fountainizer.ui.editorui.text;

import at.felixb.fountainizer.core.api.parser.CharacterInfo;
import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.types.FountainizerBlock;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.parser.FountainParserFactory;
import at.felixb.fountainizer.ui.editorui.details.CharactersView;
import at.felixb.fountainizer.ui.editorui.preview.PreviewDocument;
import at.felixb.fountainizer.ui.editorui.text.CharacterRenaming;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Where a character's name stands, to rename it: only in character lines. */
class CharacterRenamingTest {

    private static List<String> found(String text, Map<Integer, LineType> types, String... names) {
        return CharacterRenaming.places(text, types, Set.of(names)).stream()
                .map(place -> text.substring(place.start(), place.end())).toList();
    }

    @Test
    void namesInCharacterLinesOnly() {
        String text = "ROBERT (V.O.)\nRobert is here.\n\n@Robert + ALICE^\nHi.\n\n"
                + "ROBERT = ROB\nYes.\n\nROB\nNo.\n";
        Map<Integer, LineType> types = Map.of(0, LineType.CHARACTER, 1, LineType.DIALOGUE, 3, LineType.CHARACTER,
                4, LineType.DIALOGUE, 6, LineType.CHARACTER, 7, LineType.DIALOGUE, 9, LineType.CHARACTER);

        assertEquals(List.of("ROBERT", "Robert", "ROBERT"), found(text, types, "ROBERT"),
                "with extension, in a group, the full name of short names; not the dialogue, not ROB");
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
        String text = "ROBERT\nHi.\n\n@ROBERT\nHo.\n";
        Map<Integer, LineType> types = Map.of(0, LineType.CHARACTER, 3, LineType.CHARACTER);

        List<String> replacements = CharacterRenaming.edits(text, types, Set.of("ROBERT"), "McRob").stream()
                .map(CharacterRenaming.Edit::replacement).toList();

        assertEquals(List.of("@McRob", "McRob"), replacements, "not twice");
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

    /**
     * Renames in a script read by the parser and reads it again: the line stays a character line, and its
     * characters are the ones expected. The @ belongs to the line, not to one name in it.
     */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "ALICE + BOB      | BOB     | McClane | @ALICE + McClane | ALICE, McClane",
        "@ALICE + McCLANE | ALICE   | ALIZE   | @ALIZE + McCLANE | ALIZE, McCLANE",
        "@ALICE + McCLANE | McCLANE | McClane | @ALICE + McClane | ALICE, McClane",
        "@ALICE + McCLANE | McCLANE | BOB     | ALICE + BOB      | ALICE, BOB",
        "@ROBERT = Rob    | ROBERT  | BOB     | @BOB = Rob       | BOB",
        "@ANNA (cont'd)   | ANNA    | BOB     | BOB (cont'd)     | BOB",
        "@ McCLANE        | McCLANE | JOHN    | JOHN             | JOHN",
        "@Anna            | Anna    | ANNA    | ANNA             | ANNA",
        "ANNA             | ANNA    | anna    | @anna            | anna",
    })
    void theLineStaysACharacterLine(String line, String from, String to, String expected, String characters) {
        String script = "INT. ROOM - DAY\n\n" + line + "\nHello.\n";
        StringBuilder renamed = new StringBuilder(script);
        List<CharacterRenaming.Edit> edits = CharacterRenaming.edits(script, LineTypes.of(parse(script).content()),
                Set.of(FountainizerBlock.key(from)), to);
        for (int i = edits.size() - 1; i >= 0; i--) {
            renamed.replace(edits.get(i).start(), edits.get(i).end(), edits.get(i).replacement());
        }

        ParserResult after = parse(renamed.toString());
        assertEquals(expected, renamed.toString().split("\n")[2]);
        assertEquals(LineType.CHARACTER, LineTypes.of(after.content()).get(2));
        assertEquals(Set.of(characters.split(", ")), after.metaData().getCharacters().stream()
                .map(CharacterInfo::getDisplayName).collect(Collectors.toSet()));
    }

    private static ParserResult parse(String script) {
        return FountainParserFactory.create(PreviewDocument.previewOptions()).parse(script);
    }

    @Test
    void gendersInTheLanguageOfTheEditor() {
        assertEquals("male", CharactersView.keptGender(CharactersView.shownGender("male")));
        assertEquals("female", CharactersView.keptGender("Female"));
        assertEquals("Mädchen", CharactersView.keptGender(" Mädchen "), "own words as typed");
    }
}
