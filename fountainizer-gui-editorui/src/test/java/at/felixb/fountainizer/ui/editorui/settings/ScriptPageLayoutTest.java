package at.felixb.fountainizer.ui.editorui.settings;

import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.core.api.types.Rgb;
import at.felixb.fountainizer.printer.pdf.PdfHeaderFooter;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Paper, margins and the spacing of the elements; the templates. */
class ScriptPageLayoutTest {

    @Test
    void standardIsFountainizerOnLetter() {
        ScriptPageLayout standard = ScriptPageLayout.standard();
        assertEquals(ScriptPageLayout.of(ScriptPageLayout.Template.FOUNTAINIZER, ScriptPageLayout.Paper.LETTER),
                standard);
        assertEquals(492, standard.columnWidth(), 0.001);
        assertEquals(new ScriptPageLayout.Spacing(40, 80, 0, 0, ScriptPageLayout.Alignment.LEFT),
                standard.spacing(LineType.DIALOGUE));
    }

    @Test
    void everyElementHasASpacing() {
        ScriptPageLayout layout = new ScriptPageLayout(ScriptPageLayout.Paper.A5, new ScriptPageLayout.Margins(1, 2, 3,
                4), java.util.Map.of());
        for (LineType type : ScriptPageLayout.ELEMENTS) {
            assertEquals(new ScriptPageLayout.Spacing(0, 0, 0, 0, ScriptPageLayout.Alignment.LEFT),
                    layout.spacing(type));
        }
        assertEquals(ScriptPageLayout.ELEMENTS, layout.spacings().keySet());
    }

    @Test
    void hollywoodPlacesFromTheLeftEdgeOnAnyPaper() {
        for (ScriptPageLayout.Paper paper : new ScriptPageLayout.Paper[]{ScriptPageLayout.Paper.LETTER,
                ScriptPageLayout.Paper.A4,
                ScriptPageLayout.Paper.LEGAL}) {
            ScriptPageLayout layout = ScriptPageLayout.of(ScriptPageLayout.Template.HOLLYWOOD, paper);
            ScriptPageLayout.Spacing dialogue = layout.spacing(LineType.DIALOGUE);
            assertEquals(2.5F * 72, layout.margins().left() + dialogue.left(), 0.001, paper.name());
            assertEquals(6 * 72, ScriptPageLayout.width(paper) - layout.margins().right() - dialogue.right(), 0.001,
                    paper.name());
        }
    }

    @Test
    void onNarrowPaperTheDialogueEndsWithTheColumn() {
        ScriptPageLayout a5 = ScriptPageLayout.of(ScriptPageLayout.Template.HOLLYWOOD, ScriptPageLayout.Paper.A5);
        assertEquals(0, a5.spacing(LineType.DIALOGUE).right());
        assertEquals(0, a5.spacing(LineType.PARENTHETICAL).right());
    }

    @Test
    void changes() {
        ScriptPageLayout changed = ScriptPageLayout.standard().withPaper(ScriptPageLayout.Paper.A4)
                .withSpacing(LineType.HEADING, new ScriptPageLayout.Spacing(1, 2, 3, 4,
                        ScriptPageLayout.Alignment.CENTER));
        assertEquals(ScriptPageLayout.Paper.A4, changed.paper());
        assertEquals(ScriptPageLayout.Alignment.CENTER, changed.spacing(LineType.HEADING).alignment());
        assertEquals(ScriptPageLayout.standard().spacing(LineType.ACTION), changed.spacing(LineType.ACTION));
        assertThrows(IllegalArgumentException.class, () -> changed.withSpacing(LineType.EMPTY,
                new ScriptPageLayout.Spacing(0, 0, 0, 0, ScriptPageLayout.Alignment.LEFT)));
    }

    @Test
    void headerAndFooterAreOffUnlessSetAndStayWithOtherChanges() {
        assertEquals(ScriptPageLayout.HeaderFooter.NONE, ScriptPageLayout.standard().headerFooter());
        ScriptPageLayout.HeaderFooter header = new ScriptPageLayout.HeaderFooter(true, 1, 0,
                new at.felixb.fountainizer.ui.editorui.common.Colour(1, 2, 3),
                java.util.Map.of(ScriptPageLayout.HeaderFooter.Place.FOOTER_CENTER,
                        ScriptPageLayout.HeaderFooter.Field.AUTHOR));
        ScriptPageLayout layout = ScriptPageLayout.standard().withHeaderFooter(header)
                .withPaper(ScriptPageLayout.Paper.A4)
                .withMargins(new ScriptPageLayout.Margins(70, 40, 80, 80))
                .withSpacing(LineType.ACTION, new ScriptPageLayout.Spacing(1, 1, 1, 1, ScriptPageLayout.Alignment.LEFT))
                .withNumberPlace(LineType.ACTION, new ScriptPageLayout.NumberPlace(ScriptPageLayout.NumberSide.RIGHT,
                        5))
                .withCustomSpacing("x", new ScriptPageLayout.Spacing(0, 0, 0, 0, ScriptPageLayout.Alignment.LEFT));
        assertEquals(header, layout.headerFooter());
    }

    @Test
    void headerAndFooterNeedRoomInTheirMargins() {
        ScriptPageLayout.HeaderFooter header = ScriptPageLayout.HeaderFooter.NONE.withPrinted(true);
        assertEquals(0.5F + 20 + 0.5F + PdfHeaderFooter.GAP, PdfHeaderFooter.space(header), 0.001);
        ScriptPageLayout layout = ScriptPageLayout.standard().withHeaderFooter(header);
        assertEquals(false, layout.headerTooHigh(), "60 pt are enough");
        ScriptPageLayout.Margins m = layout.margins();
        ScriptPageLayout small = layout.withMargins(new ScriptPageLayout.Margins(PdfHeaderFooter.space(header) - 1,
                m.right(),
                PdfHeaderFooter.space(header) - 1, m.left()));
        assertEquals(true, small.headerTooHigh());
        assertEquals(false, small.footerTooHigh(), "the footer is empty: it is not printed");
        ScriptPageLayout withFooter = small.withHeaderFooter(header.withFields(java.util.Map.of(
                ScriptPageLayout.HeaderFooter.Place.FOOTER_CENTER, ScriptPageLayout.HeaderFooter.Field.PAGE_NUMBER)));
        assertEquals(true, withFooter.footerTooHigh());
        assertEquals(false, withFooter.headerTooHigh(), "the header is empty: it is not printed");
        assertEquals(false, small.withHeaderFooter(ScriptPageLayout.HeaderFooter.NONE).headerTooHigh(),
                "only if it is printed");
        assertThrows(IllegalArgumentException.class, () -> new ScriptPageLayout.HeaderFooter(true, -1, 0, null, null));
    }

}
