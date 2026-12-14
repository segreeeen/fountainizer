package at.felixb.fountainizer.ui.editorui.text;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Empty lines one after another become one; Fountain reads the result as before. */
class BlankLinesTest {

    @Test
    void severalEmptyLinesBecomeOne() {
        assertEquals("INT. A - DAY\n\nJim sits.\n\nAnn waits.\n",
                BlankLines.joined("INT. A - DAY\n\n\n\nJim sits.\n \t\n\n  \t\nAnn waits.\n"));
    }

    @Test
    void oneEmptyLineStaysAsItIs() {
        String text = "INT. A - DAY\n\nJim sits.\n";
        assertEquals(text, BlankLines.joined(text));
        assertEquals("A.\n\nB.", BlankLines.joined("A.\n\nB."));
        assertEquals("A.\n", BlankLines.joined("A.\n\n\n"));
    }

    @Test
    void theGapInADialogueStays() {
        String text = "JIM\nHello.\n  \nGoodbye.\n";
        assertEquals(text, BlankLines.joined(text));
    }

    @Test
    void boneyardAndTitlePageStay() {
        String text = "Title: The Test\nAuthor: Me\n\n\n\nINT. A - DAY\n\n/* old\n\n\n\nscene */\n\n\n\nEnd.\n";
        assertEquals("Title: The Test\nAuthor: Me\n\nINT. A - DAY\n\n/* old\n\n\n\nscene */\n\nEnd.\n",
                BlankLines.joined(text));
    }
}
