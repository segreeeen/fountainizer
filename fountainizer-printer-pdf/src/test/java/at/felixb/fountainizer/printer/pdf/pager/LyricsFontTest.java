package at.felixb.fountainizer.printer.pdf.pager;

import at.felixb.fountainizer.core.api.parser.StylizedTextPart;

import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertSame;

/** A line set in italics as a whole, such as lyrics, prints every part in italics. */
class LyricsFontTest {

    private static final PDFont REGULAR = PDType1Font.COURIER;
    private static final PDFont BOLD = PDType1Font.COURIER_BOLD;
    private static final PDFont ITALIC = PDType1Font.COURIER_OBLIQUE;
    private static final PDFont BOLD_ITALIC = PDType1Font.COURIER_BOLD_OBLIQUE;

    private static final Pager PAGER = new Pager() {
        @Override public float getLineHeight() { return 12; }
        @Override public float getPageWidth() { return 400; }
        @Override public float getPageHeight() { return 600; }
        @Override public PDFont getFont() { return REGULAR; }
        @Override public PDFont getBoldFont() { return BOLD; }
        @Override public PDFont getItalicFont() { return ITALIC; }
        @Override public PDFont getBoldItalicFont() { return BOLD_ITALIC; }
        @Override public int getFontSize() { return 12; }
    };

    private record Part(boolean isBold, boolean isItalic) implements StylizedTextPart {
        @Override public Optional<String> getMarkupId() { return Optional.empty(); }
        @Override public boolean isUnderline() { return false; }
        @Override public String getText() { return "la"; }
        @Override public boolean isComment() { return false; }
    }

    @Test
    void inAnItalicLineEveryPartIsItalic() {
        assertSame(ITALIC, PagerUtils.selectFont(PAGER, new Part(false, false), true));
        assertSame(ITALIC, PagerUtils.selectFont(PAGER, new Part(false, true), true));
        assertSame(BOLD_ITALIC, PagerUtils.selectFont(PAGER, new Part(true, false), true));
    }

    @Test
    void otherLinesKeepTheirEmphasis() {
        assertSame(REGULAR, PagerUtils.selectFont(PAGER, new Part(false, false), false));
        assertSame(BOLD, PagerUtils.selectFont(PAGER, new Part(true, false), false));
        assertSame(ITALIC, PagerUtils.selectFont(PAGER, new Part(false, true), false));
    }
}
