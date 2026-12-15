package at.felixb.fountainizer.core.api.types;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * How the texts of header and footer are shortened: the sides first, the middle stays centered and gets what is
 * left, the page number is never cut.
 */
class PageLayoutHeaderTest {

    private static PageLayout.HeaderFooter.Row fit(String left, String center, String right, int characters,
                                             boolean... fixed) {
        boolean[] fixedPlaces = fixed.length == 0 ? new boolean[3] : fixed;
        return PageLayout.HeaderFooter.fit(new String[]{left, center, right}, fixedPlaces, characters);
    }

    @Test
    void whatFitsStaysAsItIs() {
        assertEquals(new PageLayout.HeaderFooter.Row("Title", "Ann", "Page 1"), fit("Title", "Ann", "Page 1", 40));
        assertEquals(new PageLayout.HeaderFooter.Row("", "", ""), fit(null, null, null, 40));
    }

    @Test
    void theLongerSideIsCutWhenTwoDoNotFit() {
        // 20 characters, 2 between: 18 for both
        assertEquals(new PageLayout.HeaderFooter.Row("A very long ti…", "", "Ann"),
                fit("A very long title of a script", null, "Ann", 20));
        assertEquals(new PageLayout.HeaderFooter.Row("AAAAAAAA…", "", "BBBBBBAA…"),
                fit("AAAAAAAAAAAAAAAA", null, "BBBBBBAAAAAAAAAA", 20), "both too long: half each");
    }

    @Test
    void thePageNumberIsNeverCut() {
        assertEquals(new PageLayout.HeaderFooter.Row("A very l…", "", "Seite 120"),
                fit("A very long title of a script", null, "Seite 120", 20, false, false, true));
    }

    @Test
    void theMiddleGetsWhatTheSidesLeave() {
        // 30 characters; the longer side has 6, so the middle may have 30 - 2 * (6 + 2) = 14
        assertEquals(new PageLayout.HeaderFooter.Row("Title", "A long middle\u2026", "Page 1"),
                fit("Title", "A long middle text", "Page 1", 30));
        // no room left for the middle: it goes, the sides stay
        assertEquals(new PageLayout.HeaderFooter.Row("A long title here", "", "Page 1"),
                fit("A long title here", "Ann", "Page 1", 30));
    }

    @Test
    void besideAPageNumberInTheMiddleTheSidesAreCut() {
        // 30 characters, "Page 12" in the middle: (30 - 7) / 2 - 2 = 9 on each side
        assertEquals(new PageLayout.HeaderFooter.Row("A long t…", "Page 12", "Ann"),
                fit("A long title here", "Page 12", "Ann", 30, false, true, false));
    }
}
