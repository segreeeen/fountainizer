package at.felixb.fountainizer.ui.editorui.details;

import at.felixb.fountainizer.ui.editorui.details.NotesView;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NotesViewTest {

    @Test
    void aNoteOverSeveralLinesIsShownInOneParagraph() {
        assertEquals("erst das, dann das", NotesView.shortText("  erst das,\n   dann das \n"));
    }

    @Test
    void aLongNoteIsCut() {
        String text = NotesView.shortText("wort ".repeat(100));
        assertTrue(text.endsWith("…"));
        assertTrue(text.length() <= 161);
    }
}
