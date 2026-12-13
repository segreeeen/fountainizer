package at.felixb.fountainizer.ui.editorui.details;

import at.felixb.fountainizer.ui.editorui.common.MessageKey;
import at.felixb.fountainizer.ui.editorui.common.Messages;
import at.felixb.fountainizer.ui.editorui.details.CharactersView;
import at.felixb.fountainizer.ui.editorui.text.ScriptOutline;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Going through the takes of a character and what the entry of a character in the list says about them. */
class CharactersViewTest {

    private static final List<Integer> TAKES = List.of(4, 10, 25);

    @Test
    void fromAnywhereElseTheFirstTake() {
        assertEquals(0, CharactersView.nextTake(TAKES, 0));
        assertEquals(0, CharactersView.nextTake(TAKES, 11));
    }

    @Test
    void fromATakeTheNextOneAndFromTheLastTheFirstAgain() {
        assertEquals(1, CharactersView.nextTake(TAKES, 4));
        assertEquals(2, CharactersView.nextTake(TAKES, 10));
        assertEquals(0, CharactersView.nextTake(TAKES, 25));
    }

    @Test
    void anEntryShowsHowManyTakesAndFromWhichToWhich() {
        assertEquals(Messages.get(MessageKey.CHARACTERS_TAKES, 84) + " · 1–312",
                CharactersView.takes(character(84, 1, 312)));
        assertEquals(Messages.get(MessageKey.CHARACTERS_TAKES, 1) + " · 7", CharactersView.takes(character(1, 7, 7)));
    }

    private static ScriptOutline.Character character(int takes, int first, int last) {
        return new ScriptOutline.Character("anna", "ANNA", takes, first, last, List.of());
    }
}
