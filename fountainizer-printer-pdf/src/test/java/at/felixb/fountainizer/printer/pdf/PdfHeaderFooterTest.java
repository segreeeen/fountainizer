package at.felixb.fountainizer.printer.pdf;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * How the texts of header and footer are shortened: the sides first, the middle stays centered and gets what is
 * left, the page number is never cut.
 */
class PdfHeaderFooterTest {

    private static PdfHeaderFooter.Row fit(String left, String center, String right, int characters,
                                             boolean... fixed) {
        boolean[] fixedPlaces = fixed.length == 0 ? new boolean[3] : fixed;
        return PdfHeaderFooter.fit(new String[]{left, center, right}, fixedPlaces, characters);
    }

    @Test
    void whatFitsStaysAsItIs() {
        assertEquals(new PdfHeaderFooter.Row("Title", "Ann", "Page 1"), fit("Title", "Ann", "Page 1", 40));
        assertEquals(new PdfHeaderFooter.Row("", "", ""), fit(null, null, null, 40));
    }

    @Test
    void theLongerSideIsCutWhenTwoDoNotFit() {
        // 20 characters, 2 between: 18 for both
        assertEquals(new PdfHeaderFooter.Row("A very long ti…", "", "Ann"),
                fit("A very long title of a script", null, "Ann", 20));
        assertEquals(new PdfHeaderFooter.Row("AAAAAAAA…", "", "BBBBBBAA…"),
                fit("AAAAAAAAAAAAAAAA", null, "BBBBBBAAAAAAAAAA", 20), "both too long: half each");
    }

    @Test
    void thePageNumberIsNeverCut() {
        assertEquals(new PdfHeaderFooter.Row("A very l…", "", "Seite 120"),
                fit("A very long title of a script", null, "Seite 120", 20, false, false, true));
    }

    @Test
    void theMiddleGetsWhatTheSidesLeave() {
        // 30 characters; the longer side has 6, so the middle may have 30 - 2 * (6 + 2) = 14
        assertEquals(new PdfHeaderFooter.Row("Title", "A long middle\u2026", "Page 1"),
                fit("Title", "A long middle text", "Page 1", 30));
        // no room left for the middle: it goes, the sides stay
        assertEquals(new PdfHeaderFooter.Row("A long title here", "", "Page 1"),
                fit("A long title here", "Ann", "Page 1", 30));
    }

    @Test
    void besideAPageNumberInTheMiddleTheSidesAreCut() {
        // 30 characters, "Page 12" in the middle: (30 - 7) / 2 - 2 = 9 on each side
        assertEquals(new PdfHeaderFooter.Row("A long t…", "Page 12", "Ann"),
                fit("A long title here", "Page 12", "Ann", 30, false, true, false));
    }

    @Test
    void aBarIsPrintedOnlyIfOneOfItsPlacesIsUsed() {
        TestPageLayout.HeaderFooter bars = TestPageLayout.HeaderFooter.NONE.withPrinted(true);
        assertEquals(true, PdfHeaderFooter.prints(bars, PdfHeaderFooter.Bar.HEADER));
        assertEquals(false, PdfHeaderFooter.prints(bars, PdfHeaderFooter.Bar.FOOTER));
        assertEquals(true, PdfHeaderFooter.replacesPageNumber(bars), "the header holds it");
        TestPageLayout.HeaderFooter titleOnly = bars.withFields(java.util.Map.of(
                TestPageLayout.HeaderFooter.Place.HEADER_LEFT, TestPageLayout.HeaderFooter.Field.TITLE));
        assertEquals(false, PdfHeaderFooter.replacesPageNumber(titleOnly), "the page number stays below the text");
        TestPageLayout.HeaderFooter footerWithoutNumber = bars.withFields(java.util.Map.of(
                TestPageLayout.HeaderFooter.Place.FOOTER_LEFT, TestPageLayout.HeaderFooter.Field.AUTHOR));
        assertEquals(true, PdfHeaderFooter.replacesPageNumber(footerWithoutNumber),
                "the footer stands where it would be");
        assertEquals(false, PdfHeaderFooter.replacesPageNumber(TestPageLayout.HeaderFooter.NONE), "off");
    }
}
