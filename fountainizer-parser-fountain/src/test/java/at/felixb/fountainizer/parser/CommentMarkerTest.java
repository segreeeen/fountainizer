package at.felixb.fountainizer.parser;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CommentMarkerTest {

    private static final String M = "[!fzr[0]!]";
    private static final String M2 = "[!fzr[12]!]";

    @Test
    void spacesAroundMarkerCollapseToOne() {
        assertEquals("word word", ParserContent.removeCommentMarkers("word " + M + " word"));
        assertEquals("word word", ParserContent.removeCommentMarkers("word " + M + "word"));
        assertEquals("word word", ParserContent.removeCommentMarkers("word" + M + " word"));
    }

    @Test
    void noSpaceStaysNoSpace() {
        assertEquals("wordword", ParserContent.removeCommentMarkers("word" + M + "word"));
    }

    @Test
    void markerAtStartOrEnd() {
        assertEquals("CUT TO:", ParserContent.removeCommentMarkers(M + " CUT TO:"));
        assertEquals("text", ParserContent.removeCommentMarkers("text " + M));
    }

    @Test
    void severalMarkersInARow() {
        assertEquals("a b", ParserContent.removeCommentMarkers("a " + M + " " + M2 + " b"));
        assertEquals("ab", ParserContent.removeCommentMarkers("a" + M + M2 + "b"));
    }

    @Test
    void markerOnlyLineBecomesEmpty() {
        assertEquals("", ParserContent.removeCommentMarkers(M));
        assertEquals("", ParserContent.removeCommentMarkers(M + " " + M2));
    }

    @Test
    void textWithoutMarkerIsUnchanged() {
        assertEquals("Hello there.", ParserContent.removeCommentMarkers("Hello there."));
    }
}
