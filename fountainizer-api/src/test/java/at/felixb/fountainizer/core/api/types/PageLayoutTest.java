package at.felixb.fountainizer.core.api.types;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Paper, margins and the spacing of the elements; the templates. */
class PageLayoutTest {

    @Test
    void standardIsFountainizerOnLetter() {
        PageLayout standard = PageLayout.standard();
        assertEquals(PageLayout.of(PageLayout.Template.FOUNTAINIZER, PageLayout.Paper.LETTER), standard);
        assertEquals(492, standard.columnWidth(), 0.001);
        assertEquals(new PageLayout.Spacing(40, 80, 0, 0, PageLayout.Alignment.LEFT),
                standard.spacing(LineType.DIALOGUE));
    }

    @Test
    void everyElementHasASpacing() {
        PageLayout layout = new PageLayout(PageLayout.Paper.A5, new PageLayout.Margins(1, 2, 3, 4), java.util.Map.of());
        for (LineType type : PageLayout.ELEMENTS) {
            assertEquals(new PageLayout.Spacing(0, 0, 0, 0, PageLayout.Alignment.LEFT), layout.spacing(type));
        }
        assertEquals(PageLayout.ELEMENTS, layout.spacings().keySet());
    }

    @Test
    void hollywoodPlacesFromTheLeftEdgeOnAnyPaper() {
        for (PageLayout.Paper paper : new PageLayout.Paper[]{PageLayout.Paper.LETTER, PageLayout.Paper.A4,
                PageLayout.Paper.LEGAL}) {
            PageLayout layout = PageLayout.of(PageLayout.Template.HOLLYWOOD, paper);
            PageLayout.Spacing dialogue = layout.spacing(LineType.DIALOGUE);
            assertEquals(2.5F * 72, layout.margins().left() + dialogue.left(), 0.001, paper.name());
            assertEquals(6 * 72, paper.width() - layout.margins().right() - dialogue.right(), 0.001, paper.name());
        }
    }

    @Test
    void onNarrowPaperTheDialogueEndsWithTheColumn() {
        PageLayout a5 = PageLayout.of(PageLayout.Template.HOLLYWOOD, PageLayout.Paper.A5);
        assertEquals(0, a5.spacing(LineType.DIALOGUE).right());
        assertEquals(0, a5.spacing(LineType.PARENTHETICAL).right());
    }

    @Test
    void changes() {
        PageLayout changed = PageLayout.standard().withPaper(PageLayout.Paper.A4)
                .withSpacing(LineType.HEADING, new PageLayout.Spacing(1, 2, 3, 4, PageLayout.Alignment.CENTER));
        assertEquals(PageLayout.Paper.A4, changed.paper());
        assertEquals(PageLayout.Alignment.CENTER, changed.spacing(LineType.HEADING).alignment());
        assertEquals(PageLayout.standard().spacing(LineType.ACTION), changed.spacing(LineType.ACTION));
        assertThrows(IllegalArgumentException.class, () -> changed.withSpacing(LineType.EMPTY,
                new PageLayout.Spacing(0, 0, 0, 0, PageLayout.Alignment.LEFT)));
    }

    @Test
    void headerAndFooterAreOffUnlessSetAndStayWithOtherChanges() {
        assertEquals(PageLayout.HeaderFooter.NONE, PageLayout.standard().headerFooter());
        PageLayout.HeaderFooter header = new PageLayout.HeaderFooter(true, 1, 0, new Rgb(1, 2, 3),
                java.util.Map.of(PageLayout.HeaderFooter.Place.FOOTER_CENTER, PageLayout.HeaderFooter.Field.AUTHOR));
        PageLayout layout = PageLayout.standard().withHeaderFooter(header)
                .withPaper(PageLayout.Paper.A4)
                .withMargins(new PageLayout.Margins(70, 40, 80, 80))
                .withSpacing(LineType.ACTION, new PageLayout.Spacing(1, 1, 1, 1, PageLayout.Alignment.LEFT))
                .withNumberPlace(LineType.ACTION, new PageLayout.NumberPlace(PageLayout.NumberSide.RIGHT, 5))
                .withCustomSpacing("x", new PageLayout.Spacing(0, 0, 0, 0, PageLayout.Alignment.LEFT));
        assertEquals(header, layout.headerFooter());
    }

    @Test
    void headerAndFooterNeedRoomInTheirMargins() {
        PageLayout.HeaderFooter header = PageLayout.HeaderFooter.NONE.withPrinted(true);
        assertEquals(0.5F + 20 + 0.5F + PageLayout.HeaderFooter.GAP, header.space(), 0.001);
        PageLayout layout = PageLayout.standard().withHeaderFooter(header);
        assertEquals(false, layout.headerTooHigh(), "60 pt are enough");
        PageLayout.Margins m = layout.margins();
        PageLayout small = layout.withMargins(new PageLayout.Margins(header.space() - 1, m.right(),
                header.space() - 1, m.left()));
        assertEquals(true, small.headerTooHigh());
        assertEquals(false, small.footerTooHigh(), "the footer is empty: it is not printed");
        PageLayout withFooter = small.withHeaderFooter(header.withFields(java.util.Map.of(
                PageLayout.HeaderFooter.Place.FOOTER_CENTER, PageLayout.HeaderFooter.Field.PAGE_NUMBER)));
        assertEquals(true, withFooter.footerTooHigh());
        assertEquals(false, withFooter.headerTooHigh(), "the header is empty: it is not printed");
        assertEquals(false, small.withHeaderFooter(PageLayout.HeaderFooter.NONE).headerTooHigh(),
                "only if it is printed");
        assertThrows(IllegalArgumentException.class, () -> new PageLayout.HeaderFooter(true, -1, 0, null, null));
    }

    @Test
    void aBarIsPrintedOnlyIfOneOfItsPlacesIsUsed() {
        PageLayout.HeaderFooter bars = PageLayout.HeaderFooter.NONE.withPrinted(true);
        assertEquals(true, bars.prints(PageLayout.HeaderFooter.Bar.HEADER));
        assertEquals(false, bars.prints(PageLayout.HeaderFooter.Bar.FOOTER));
        assertEquals(true, bars.replacesPageNumber(), "the header holds it");
        PageLayout.HeaderFooter titleOnly = bars.withFields(java.util.Map.of(
                PageLayout.HeaderFooter.Place.HEADER_LEFT, PageLayout.HeaderFooter.Field.TITLE));
        assertEquals(false, titleOnly.replacesPageNumber(), "the page number stays below the text");
        PageLayout.HeaderFooter footerWithoutNumber = bars.withFields(java.util.Map.of(
                PageLayout.HeaderFooter.Place.FOOTER_LEFT, PageLayout.HeaderFooter.Field.AUTHOR));
        assertEquals(true, footerWithoutNumber.replacesPageNumber(), "the footer stands where it would be");
        assertEquals(false, PageLayout.HeaderFooter.NONE.replacesPageNumber(), "off");
    }
}
