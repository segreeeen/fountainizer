package at.felixb.fountainizer.ui.editorui.text;

import at.felixb.fountainizer.core.api.types.LineType;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tab in a dialogue goes on in a new line of dialogue; in an empty line it switches between dialogue and
 * parenthetical. Enter in a parenthetical goes on below it.
 */
class TabInDialogueTest {

    /** The text after Tab at the "|", with a "|" where the cursor is then; none outside a dialogue. */
    private static Optional<String> tab(String textWithCursor) {
        int caret = textWithCursor.indexOf('|');
        String text = textWithCursor.replace("|", "");
        return LineEdits.tabInDialogue(text, caret, caret, Map.of()).map(edit -> withCursor(text, edit));
    }

    private static String withCursor(String text, ScriptEdits.Edit edit) {
        String changed = text.substring(0, edit.from()) + edit.replacement() + text.substring(edit.to());
        return changed.substring(0, edit.selectionStart()) + "|" + changed.substring(edit.selectionStart());
    }

    @Test
    void atTheEndOfALineOfDialogueANewLineOfDialogue() {
        assertEquals(Optional.of("JIM\nHallo.\n|"), tab("JIM\nHallo.|"));
        assertEquals(Optional.of("JIM\nHallo.\n|\nWie geht's?"), tab("JIM\nHallo.|\nWie geht's?"));
    }

    @Test
    void inTheTextTheRestGoesIntoANewLineOfDialogue() {
        assertEquals(Optional.of("JIM\nHallo.\n|Wie geht's?"), tab("JIM\nHallo. |Wie geht's?"));
        assertEquals(Optional.of("JIM\nHal\n|lo."), tab("JIM\nHal|lo."));
    }

    @Test
    void beforeTheTextNothingChanges() {
        assertEquals(Optional.of("JIM\n|Hallo."), tab("JIM\n|Hallo."), "an empty line would end the dialogue");
    }

    @Test
    void anEmptyLineBecomesAParentheticalAndBack() {
        assertEquals(Optional.of("JIM\n(|)"), tab("JIM\n|"));
        assertEquals(Optional.of("JIM\n|"), tab("JIM\n(|)"));
        assertEquals(Optional.of("JIM\nHallo.\n(|)"), tab("JIM\nHallo.\n|"));
    }

    @Test
    void twoTabsAtTheEndOfDialogueStartAParenthetical() {
        String once = tab("JIM\nHallo.|").orElseThrow();
        assertEquals(Optional.of("JIM\nHallo.\n(|)"), tab(once));
    }

    @Test
    void inAParentheticalWithTextANewLineOfDialogueBelowIt() {
        assertEquals(Optional.of("JIM\n(leise)\n|"), tab("JIM\n(leise|)"));
        assertEquals(Optional.of("JIM\n(leise)\n|\nHallo."), tab("JIM\n(le|ise)\nHallo."));
    }

    @Test
    void theParseCountsAsWellAsTheLooksOfTheCharacter() {
        String text = "McCLANE\nJa.";
        assertEquals(Optional.empty(), LineEdits.tabInDialogue(text, text.length(), text.length(), Map.of()),
                "mixed case looks like no character");
        assertEquals("McCLANE\nJa.\n|", LineEdits.tabInDialogue(text, text.length(), text.length(),
                        Map.of(0, LineType.CHARACTER, 1, LineType.DIALOGUE))
                .map(edit -> withCursor(text, edit)).orElseThrow());
    }

    @Test
    void notOutsideADialogue() {
        assertEquals(Optional.empty(), tab("Jim sits.\nHe waits.|"), "action");
        assertEquals(Optional.empty(), tab("JIM|"), "the character itself");
        assertEquals(Optional.empty(), tab("JIM\nHallo.\n\n|"), "after the dialogue");
        String text = "JIM\nHallo.";
        assertEquals(Optional.empty(), LineEdits.tabInDialogue(text, 4, text.length(), Map.of()), "a selection");
    }

    @Test
    void enterInAParentheticalGoesOnBelowIt() {
        String text = "JIM\n(leise)\nHallo.";
        int inside = "JIM\n(leise".length();
        assertEquals("JIM\n(leise)\n|\nHallo.",
                withCursor(text, LineEdits.enter(text, inside, inside, Map.of(), false)));
        int before = "JIM\n".length();
        assertEquals(before, LineEdits.enter(text, before, before, Map.of(), false).from(),
                "before the bracket the parenthetical goes down");
        assertEquals(inside, LineEdits.enter(text, inside, inside, Map.of(), true).from(),
                "Shift+Enter breaks where the cursor is");
    }
}
