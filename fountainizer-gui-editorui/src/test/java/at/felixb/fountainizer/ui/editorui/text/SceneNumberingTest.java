package at.felixb.fountainizer.ui.editorui.text;

import at.felixb.fountainizer.ui.editorui.script.ScriptProcessor;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Scenes without a number of their own have their place among the scenes; fixing writes the place into every heading. */
class SceneNumberingTest {

    private static List<ScriptOutline.Scene> scenes(String text) {
        return ScriptOutline.of(new ScriptProcessor().process(text).parsed()).scenes();
    }

    private static String fixed(String text) {
        StringBuilder result = new StringBuilder(text);
        List<CharacterRenaming.Edit> edits = SceneNumbering.fixed(text, scenes(text));
        for (CharacterRenaming.Edit edit : edits.reversed()) {
            result.replace(edit.start(), edit.end(), edit.replacement());
        }
        return result.toString();
    }

    @Test
    void scenesWithoutAWrittenNumberHaveTheirPlace() {
        List<ScriptOutline.Scene> scenes = scenes("""
                INT. A - DAY

                INT. B - DAY #12A#

                INT. C - DAY

                INT. D - DAY #I-1-A#

                INT. E - DAY
                """);
        assertEquals(List.of("1", "12A", "3", "I-1-A", "5"),
                scenes.stream().map(ScriptOutline.Scene::sceneNumber).toList());
        assertEquals(List.of(false, true, false, true, false),
                scenes.stream().map(ScriptOutline.Scene::written).toList());
        assertEquals("INT. B - DAY", scenes.get(1).heading());
        assertEquals(List.of(1, 2, 3, 4, 5), scenes.stream().map(ScriptOutline.Scene::number).toList());
    }

    @Test
    void fixingWritesTheCountedNumbersIntoTheHeadings() {
        assertEquals("""
                Action.

                INT. A - DAY #1#

                Jim sits.

                INT. B - DAY #2#

                .FLASHBACK #3#
                """, fixed("""
                Action.

                INT. A - DAY  \t

                Jim sits.

                INT. B - DAY #7#

                .FLASHBACK
                """));
    }

    @Test
    void aLowerWrittenNumberDoesNotRestartTheCount() {
        List<ScriptOutline.Scene> scenes = scenes("""
                INT. A - DAY

                INT. B - DAY

                INT. C - DAY

                INT. D - DAY #1#

                INT. E - DAY
                """);
        assertEquals(List.of("1", "2", "3", "1", "5"),
                scenes.stream().map(ScriptOutline.Scene::sceneNumber).toList());
    }

    @Test
    void fixingReplacesEveryWrittenNumberByThePlace() {
        assertEquals("INT. A - DAY #1#\n\nINT. B - DAY #2#\n\nINT. C - DAY #3#\n",
                fixed("INT. A - DAY #4#\n\nINT. B - DAY #2a#  \n\nINT. C - DAY #I-1-A#\n"));
    }

    @Test
    void withEveryPlaceWrittenNothingChanges() {
        String text = "INT. A - DAY #1#\n\nINT. B - DAY #2#\n";
        assertTrue(SceneNumbering.fixed(text, scenes(text)).isEmpty());
    }
}
