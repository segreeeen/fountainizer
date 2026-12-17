package at.felixb.fountainizer.printer.pdf.content;

import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.StylizedText;
import at.felixb.fountainizer.core.api.parser.extension.CustomLineType;
import at.felixb.fountainizer.core.api.types.HeadingType;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.core.api.types.PageLayout;
import at.felixb.fountainizer.printer.pdf.TestPageLayout;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Lyrics sung inside dialogue go into the dialogue column; the lines of one song have no gap between them. */
class PdfLineWrapperLyricsTest {

    private static final TestPageLayout STANDARD = TestPageLayout.standard();

    /** Minimal line, linked to its neighbors by {@link #chain(LineType...)}. */
    private static final class StubLine implements Line {
        @Override public String getPlainText() { return java.util.Objects.requireNonNullElse(getText(), ""); }
        @Override public Optional<String> getSceneNumber() { return Optional.empty(); }
        @Override public int getSectionLevel() { return 0; }
        @Override public Optional<CustomLineType> getCustomType() { return Optional.empty(); }
        private final LineType type;
        private StubLine prev;
        private StubLine next;

        StubLine(LineType type) {
            this.type = type;
        }

        @Override public LineType getLineType() { return type; }
        @Override public HeadingType getHeadingType() { return null; }
        @Override public int getLineNr() { return 0; }
        @Override public boolean emptyText() { return type == LineType.EMPTY; }
        @Override public boolean isDualDialogue() { return false; }
        @Override public int getLineTypeNumber() { return 0; }
        @Override public String getText() { return type == LineType.EMPTY ? null : "text"; }
        @Override public Line getPrev() { return prev; }
        @Override public Line getNext() { return next; }
        @Override public boolean hasNext() { return next != null; }
        @Override public boolean hasPrev() { return prev != null; }
        @Override public StylizedText getRichString() { return null; }
        @Override public Optional<String> getNumber() { return Optional.empty(); }
    }

    private static List<StubLine> chain(LineType... types) {
        List<StubLine> lines = java.util.Arrays.stream(types).map(StubLine::new).toList();
        for (int i = 1; i < lines.size(); i++) {
            lines.get(i - 1).next = lines.get(i);
            lines.get(i).prev = lines.get(i - 1);
        }
        return lines;
    }

    private static Paragraph paragraph(Line l) {
        return new PdfLineWrapper(l, STANDARD).getParagraphForPDF().getFirst();
    }

    @Test
    void lyricsInDialogueUseDialogueMargins() {
        List<StubLine> l = chain(LineType.CHARACTER, LineType.LYRICS, LineType.LYRICS, LineType.DIALOGUE);
        for (int i : new int[]{1, 2}) {
            Paragraph p = paragraph(l.get(i));
            assertFalse(p.isCentered());
            assertEquals(STANDARD.spacing(LineType.DIALOGUE).left(), p.getMarginLeft());
            assertEquals(STANDARD.spacing(LineType.DIALOGUE).right(), p.getMarginRight());
            assertEquals(0F, p.getMarginBottom());
        }
    }

    @Test
    void commentBetweenCharacterAndLyricsIsIgnored() {
        List<StubLine> l = chain(LineType.CHARACTER, LineType.COMMENT, LineType.LYRICS);
        assertTrue(PdfLineWrapper.isInDialogueBlock(l.get(2)));
    }

    @Test
    void standaloneLyricsStayCenteredWithoutGapBetweenLines() {
        List<StubLine> l = chain(LineType.ACTION, LineType.EMPTY, LineType.LYRICS, LineType.COMMENT, LineType.LYRICS,
                LineType.EMPTY);
        Paragraph first = paragraph(l.get(2));
        Paragraph last = paragraph(l.get(4));
        assertTrue(first.isCentered());
        assertEquals(STANDARD.spacing(LineType.LYRICS).left(), first.getMarginLeft());
        assertEquals(0F, first.getMarginBottom());
        assertEquals(STANDARD.spacing(LineType.LYRICS).after(), last.getMarginBottom());
    }

    @Test
    void lyricsAfterActionAreNotDialogue() {
        List<StubLine> l = chain(LineType.ACTION, LineType.LYRICS);
        assertFalse(PdfLineWrapper.isInDialogueBlock(l.get(1)));
    }
}
