package at.hsol.fountainizer.ui.editorui.text;

import at.hsol.fountainizer.ui.editorui.details.ScenesView;
import at.hsol.fountainizer.ui.editorui.script.ScriptProcessor;
import at.hsol.fountainizer.ui.editorui.text.ScriptOutline;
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
        List<ScriptOutline.Scene> scenes = outline(SCRIPT).scenes();
        assertEquals(List.of(1, 2), scenes.stream().map(ScriptOutline.Scene::number).toList());
        assertEquals(List.of(0, 8), scenes.stream().map(ScriptOutline.Scene::line).toList());
        assertEquals(List.of("INT. HAUS - TAG", "DER GARTEN"), scenes.stream().map(ScriptOutline.Scene::heading).toList());
    }

    @Test
    void everySceneKnowsWhoSpeaksInItWithTheirTakesThere() {
        List<ScriptOutline.Scene> scenes = outline(SCRIPT).scenes();
        assertEquals(List.of(new ScriptOutline.SceneCharacter("robert", "ROBERT", List.of(2)),
                new ScriptOutline.SceneCharacter("anna", "ANNA", List.of(5))), scenes.get(0).characters());
        assertEquals(List.of(new ScriptOutline.SceneCharacter("robert", "ROBERT", List.of(10, 13)),
                        new ScriptOutline.SceneCharacter("anna", "ANNA", List.of(13, 16))), scenes.get(1).characters(),
                "abbreviations and groups count for the character");
        assertEquals("ROBERT (1), ANNA (1)", ScenesView.speakers(scenes.get(0)));
    }

    @Test
    void whatComesBeforeTheFirstHeadingIsInNoScene() {
        List<ScriptOutline.Scene> scenes = outline("ANNA\nHallo.\n\nINT. HAUS - TAG\n\nBOB\nJa.").scenes();
        assertEquals(1, scenes.size());
        assertEquals(List.of(new ScriptOutline.SceneCharacter("bob", "BOB", List.of(5))), scenes.getFirst().characters());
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
