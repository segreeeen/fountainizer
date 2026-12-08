package at.hsol.fountainizer.ui.editorui;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The scenes and characters of spec 4.25 and 4.26, as the script details list them. */
class ScriptOutlineTest {

    private static final String SCRIPT = String.join("\n",
            "INT. HAUS - TAG", "", "ROBERT = ROB", "Hallo.", "", "ANNA (V.O.)", "Na?", "",
            ".DER GARTEN", "", "ROB", "Gut.", "", "ANNA + ROBERT", "Wir gehen.", "", "ANNA", "Ja.");

    private static ScriptOutline outline(String text) {
        return ScriptOutline.of(new ScriptProcessor().process(text).parsed());
    }

    @Test
    void theScenesAreNumberedWithTheirLinesAndHeadings() {
        assertEquals(List.of(new ScriptOutline.Scene(1, 0, "INT. HAUS - TAG"),
                new ScriptOutline.Scene(2, 8, "DER GARTEN")), outline(SCRIPT).scenes());
    }

    @Test
    void everyCharacterHasTheLinesOfItsTakesAbbreviationsAndGroupsIncluded() {
        List<ScriptOutline.Character> characters = outline(SCRIPT).characters();
        assertEquals(2, characters.size());
        ScriptOutline.Character robert = named(characters, "ROBERT");
        assertEquals("ROBERT", robert.name());
        assertEquals(3, robert.takes());
        assertEquals(1, robert.firstTake());
        assertEquals(4, robert.lastTake());
        assertEquals(List.of(2, 10, 13), robert.takeLines());
        ScriptOutline.Character anna = named(characters, "ANNA");
        assertEquals("ANNA", anna.name());
        assertEquals(List.of(5, 13, 16), anna.takeLines());
    }

    private static ScriptOutline.Character named(List<ScriptOutline.Character> characters, String name) {
        return characters.stream().filter(character -> character.name().equals(name)).findFirst().orElseThrow();
    }

    @Test
    void sortedByTakesTheMostComeFirstEqualOnesByName() {
        List<ScriptOutline.Character> characters = outline(SCRIPT + "\n\nBOB\nUnd ich?").characters().stream()
                .sorted(ScriptOutline.CharacterSort.TAKES.comparator()).toList();
        assertEquals(List.of("ANNA", "ROBERT", "BOB"), characters.stream().map(ScriptOutline.Character::name).toList());
        List<ScriptOutline.Character> byName = characters.stream()
                .sorted(ScriptOutline.CharacterSort.NAME.comparator()).toList();
        assertEquals(List.of("ANNA", "BOB", "ROBERT"), byName.stream().map(ScriptOutline.Character::name).toList());
    }

    @Test
    void anEmptyScriptHasNeither() {
        assertEquals(ScriptOutline.EMPTY, outline(""));
    }
}
