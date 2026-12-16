package at.felixb.fountainizer.printer.html;

import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.core.api.types.PageLayout;
import at.felixb.fountainizer.core.api.types.Rgb;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The header of the pages of the script, as the PDF prints it: name at the left, page number at the right. */
class HtmlHeaderTest {

    private static final TestPageLayout.HeaderFooter ON = TestPageLayout.HeaderFooter.NONE.withPrinted(true);

    private Locale locale;

    @BeforeEach
    void english() {
        locale = Locale.getDefault();
        Locale.setDefault(Locale.ENGLISH);
    }

    @AfterEach
    void restore() {
        Locale.setDefault(locale);
    }

    private static String print(TestPageLayout.HeaderFooter header, boolean pageNumbers, String scriptName) {
        List<HtmlDualDialogueTest.DualLine> all = new ArrayList<>();
        Object[] lines = {LineType.ACTION, "Jim sits.", LineType.EMPTY, "", LineType.CHARACTER, "JIM",
                LineType.DIALOGUE, "Hello."};
        for (int i = 0; i < lines.length; i += 2) {
            all.add(new HtmlDualDialogueTest.DualLine((LineType) lines[i], false, all.size(), (String) lines[i + 1],
                    all));
        }
        TestOptions options = new TestOptions();
        options.setPrintPageNumbers(pageNumbers);
        options.setScriptName(scriptName);
        options.setPageLayout(TestPageLayout.standard().withHeaderFooter(header));
        String html = new HtmlPrinter(options).printToString(
                new HtmlLineNrTest.StubResult(new HtmlDualDialogueTest.DualContent(new ArrayList<Line>(all))));
        return html.substring(html.indexOf("<body")); // the pages, without the style sheet
    }

    @Test
    void theHeaderHoldsTheNameAndThePageNumber() {
        String html = print(ON, true, "My Script");
        assertTrue(html.contains("<div class=\"page-bar page-header\"><span class=\"page-bar-left\">My Script</span>"
                + "<span class=\"page-bar-right\">Page 1</span></div>"), html);
        assertFalse(html.contains("page-footer"), "the footer is empty: it is not printed");
        assertFalse(html.contains("class=\"page-number\""), "no number at the bottom");
    }

    @Test
    void withoutPageNumbersOnlyTheName() {
        String html = print(ON, false, "My Script");
        assertTrue(html.contains("<span class=\"page-bar-left\">My Script</span></div>"), html);
        assertFalse(html.contains("page-bar-right\">"), html);
    }

    @Test
    void withoutHeaderAndFooterTheNumberStaysAtTheBottom() {
        String html = print(TestPageLayout.HeaderFooter.NONE, true, "My Script");
        assertFalse(html.contains("page-bar"), html);
        assertTrue(html.contains("<div class=\"page-number\">1</div>"), html);
    }

    @Test
    void theBarsSitInTheMarginsWithTheirLinesAndBackground() {
        TestPageLayout layout = TestPageLayout.standard().withHeaderFooter(new TestPageLayout.HeaderFooter(true, 1,
                0.5F,
                new TestRgb(0xee, 0xdd, 0xcc), TestPageLayout.HeaderFooter.NONE.fields()));
        String css = HtmlPageLayout.css(layout);
        double space = HtmlHeaderFooter.space(layout.headerFooter());
        assertTrue(css.contains(String.format(Locale.ROOT, ".page-header { top: %.2fpx; }",
                (layout.margins().top() - space) * HtmlPages.PX_PER_POINT)), css);
        assertTrue(css.contains(String.format(Locale.ROOT, ".page-footer { bottom: %.2fpx; }",
                (layout.margins().bottom() - space) * HtmlPages.PX_PER_POINT)), css);
        assertTrue(css.contains("border-top: 1.33px solid black"), css);
        assertTrue(css.contains("border-bottom: 0.67px solid black"), css);
        assertTrue(css.contains("background: #eeddcc"), css);
        assertTrue(css.contains(".page-bar-center { left: 50%; transform: translateX(-50%); }"), css);
    }

    @Test
    void aFooterWithoutThePageNumberTakesItsPlace() {
        String html = print(ON.withFields(java.util.Map.of(PageLayout.HeaderFooter.Place.FOOTER_CENTER,
                PageLayout.HeaderFooter.Field.FILE_NAME)), true, "My Script");
        assertTrue(html.contains("<div class=\"page-bar page-footer\"><span class=\"page-bar-center\">My Script"
                + "</span></div>"), html);
        assertFalse(html.contains("page-header"), html);
        assertFalse(html.contains("class=\"page-number\""), html);
    }

    @Test
    void withNeitherAFooterNorThePageNumberInTheHeaderItStaysAtTheBottom() {
        String html = print(ON.withFields(java.util.Map.of(PageLayout.HeaderFooter.Place.HEADER_LEFT,
                PageLayout.HeaderFooter.Field.FILE_NAME)), true, "My Script");
        assertTrue(html.contains("<div class=\"page-number\">1</div>"), html);
    }
}
