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
}
