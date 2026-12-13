package at.felixb.fountainizer.ui.editorui.text;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LineDiffTest {

    private static void turns(String from, String to) {
        assertEquals(to, CharacterRenaming.applied(from, LineDiff.edits(from, to)), from + " into " + to);
    }

    @Test
    void sameTextNoChange() {
        assertEquals(List.of(), LineDiff.edits("ANNA\nHi.\n", "ANNA\nHi.\n"));
    }

    @Test
    void onlyThePartThatDiffers() {
        assertEquals(List.of(new CharacterRenaming.Edit(5, 9, "BOB"), new CharacterRenaming.Edit(31, 35, "BOB")),
                LineDiff.edits("Hi.\n\nANNA (V.O.)\nHo.\n\n@ALICE + ANNA\nNo.",
                        "Hi.\n\nBOB (V.O.)\nHo.\n\n@ALICE + BOB\nNo."));
    }

    @Test
    void growingAndShrinking() {
        turns("FELIX\nHi.", "FELIXA\nHi.");
        turns("FELIXA\nHi.", "FELIX\nHi.");
        turns("ANNA\nHi.", "@Anna\nHi.");
        turns("AA\n", "AAA\n");
        turns("ABA\n", "A\n");
    }

    @Test
    void differentNumberOfLines() {
        turns("A\nB", "A\nB\nC");
        turns("A\nB\nC", "A\nX");
        turns("", "A\n");
    }
}
