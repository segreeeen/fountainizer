package at.felixb.fountainizer.ui.editorui.text;

import at.felixb.fountainizer.ui.editorui.text.EmphasisScanner.Emphasis;
import at.felixb.fountainizer.ui.editorui.text.EmphasisScanner;
import org.junit.jupiter.api.Test;

import java.util.List;

import static at.felixb.fountainizer.ui.editorui.text.EmphasisScanner.Kind.BOLD;
import static at.felixb.fountainizer.ui.editorui.text.EmphasisScanner.Kind.ITALIC;
import static at.felixb.fountainizer.ui.editorui.text.EmphasisScanner.Kind.UNDERLINE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Fountain emphasis in one line; the ranges include the markup characters, which the editor shows. */
class EmphasisScannerTest {

    @Test
    void italic() {
        assertEquals(List.of(new Emphasis(ITALIC, 2, 5)), EmphasisScanner.scan("a *b* c"));
    }

    @Test
    void bold() {
        assertEquals(List.of(new Emphasis(BOLD, 0, 8)), EmphasisScanner.scan("**bold** text"));
    }

    @Test
    void boldItalic() {
        assertEquals(List.of(new Emphasis(BOLD, 0, 7), new Emphasis(ITALIC, 0, 7)), EmphasisScanner.scan("***x***"));
    }

    @Test
    void underline() {
        assertEquals(List.of(new Emphasis(UNDERLINE, 4, 11)), EmphasisScanner.scan("not _under_ this"));
    }

    @Test
    void italicInsideBold() {
        List<Emphasis> found = EmphasisScanner.scan("**bold *and italic* text**");
        assertEquals(List.of(new Emphasis(BOLD, 0, 26), new Emphasis(ITALIC, 7, 19)), found);
    }

    @Test
    void boldAndItalicNextToEachOther() {
        assertEquals(List.of(new Emphasis(BOLD, 0, 5), new Emphasis(ITALIC, 6, 9)), EmphasisScanner.scan("**a** *b*"));
    }

    @Test
    void underlinedBold() {
        assertEquals(List.of(new Emphasis(BOLD, 1, 7), new Emphasis(UNDERLINE, 0, 8)), EmphasisScanner.scan("_**ab**_"));
    }

    @Test
    void spaceAfterOpeningOrBeforeClosingIsNoEmphasis() {
        assertTrue(EmphasisScanner.scan("5 * 3 * 2").isEmpty());
        assertTrue(EmphasisScanner.scan("* a*").isEmpty());
        assertTrue(EmphasisScanner.scan("*a *").isEmpty());
    }

    @Test
    void escapedMarkupIsNoEmphasis() {
        assertTrue(EmphasisScanner.scan("\\*not italic\\*").isEmpty());
        assertTrue(EmphasisScanner.scan("\\_not underlined\\_").isEmpty());
    }

    @Test
    void twoBackslashesAreAnEscapedBackslashAndTheDelimiterCounts() {
        assertEquals(List.of(new Emphasis(ITALIC, 2, 5)), EmphasisScanner.scan("\\\\*a*"));
    }

    @Test
    void unclosedIsNoEmphasis() {
        assertTrue(EmphasisScanner.scan("*open").isEmpty());
        assertTrue(EmphasisScanner.scan("**").isEmpty());
    }
}
