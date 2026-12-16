package at.felixb.fountainizer.ui.editorui.editor;

import at.felixb.fountainizer.core.api.parser.Content;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.printer.pdf.PdfLayout;
import at.felixb.fountainizer.ui.editorui.editor.ScriptLayout;
import at.felixb.fountainizer.ui.editorui.script.ScriptProcessor;
import at.felixb.fountainizer.ui.editorui.settings.ScriptPageLayout;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The screenplay layout of the editor: indents of the print, in characters of the editor. */
class ScriptLayoutTest {

    /** Courier Prime 15 px is 9 px wide per character: 1.25 px per point of the print. */
    private static final double CHARACTER = 9;
    private static final double SCALE = CHARACTER / PdfLayout.CHARACTER_WIDTH;
    private static final ScriptPageLayout STANDARD = ScriptPageLayout.standard();
    private static final double COLUMN = STANDARD.columnWidth() * SCALE;

    private static Content parse(String text) {
        return new ScriptProcessor().process(text).parsed().content();
    }

    @Test
    void everyLineGetsTheClassOfItsType() {
        String text = "INT. HAUS - TAG\n\nAnna kommt.\n\nANNA\n(leise)\nHallo.\n\nCUT TO:\n\n> ENDE <";
        List<String> classes = ScriptLayout.lineClasses(parse(text), 11);
        assertEquals(Arrays.asList("layout-heading", null, "layout-action", null, "layout-character",
                "layout-parenthetical", "layout-dialogue", null, "layout-transition", null, "layout-centered"),
                classes);
    }

    @Test
    void titlePageAndEmptyLinesHaveNoLayout() {
        assertNull(ScriptLayout.styleClassOf(LineType.TITLEPAGE_TITLE));
        assertNull(ScriptLayout.styleClassOf(LineType.EMPTY));
        assertNull(ScriptLayout.styleClassOf(null));
    }

    @Test
    void indentsAreThoseOfThePrintInCharacters() {
        String css = ScriptLayout.css(STANDARD, CHARACTER, COLUMN);
        // dialogue: 40 pt left, 80 pt right in print
        assertEquals(px(0.0, 80 * SCALE, 40 * SCALE), padding(css, "layout-dialogue"));
        assertEquals(px(6.0, 0.0, 80 * SCALE), padding(css, "layout-heading")); // and space above
        assertTrue(rule(css, "layout-transition").contains("-fx-text-alignment: right;"));
        assertTrue(rule(css, "layout-centered").contains("-fx-text-alignment: center;"));
    }

    @Test
    void indentsAndTheSpaceAboveAHeadingGrowWithTheZoom() {
        String css = ScriptLayout.css(STANDARD, 2 * CHARACTER, 2 * COLUMN); // 200 %
        assertEquals(px(12.0, 0.0, 160 * SCALE), padding(css, "layout-heading"));
        assertEquals(px(0.0, 160 * SCALE, 80 * SCALE), padding(css, "layout-dialogue"));
    }

    @Test
    void theSizeOfTextAndLineNumbersIsARuleOfItsOwn() {
        String css = ScriptLayout.fontCss(22.5, 19.5);
        assertTrue(css.contains(".script-editor .text,\n.script-editor .take-number {\n    -fx-font-size: 22.50px;"), css);
        assertTrue(css.contains(".script-editor .lineno {\n    -fx-font-size: 19.50px;"), css);
    }

    @Test
    void anotherPageLayoutIndentsOtherwise() {
        ScriptPageLayout hollywood = ScriptPageLayout.of(ScriptPageLayout.Template.HOLLYWOOD,
                ScriptPageLayout.Paper.A4);
        String css = ScriptLayout.css(hollywood, CHARACTER, hollywood.columnWidth() * SCALE);
        // character at 3.7", the column starts at 1.5"
        assertEquals(px(0.0, 0.0, 2.2 * 72 * SCALE), padding(css, "layout-character"));
    }

    @Test
    void aWideEditorKeepsTheColumnOfThePrint() {
        double wide = COLUMN + 300;
        assertEquals(300 + 80 * SCALE, padding(ScriptLayout.css(STANDARD, CHARACTER, wide), "layout-dialogue").get(1),
                0.1);
        // a narrow one wraps earlier; the indents stay
        assertEquals(px(0.0, 80 * SCALE, 40 * SCALE),
                padding(ScriptLayout.css(STANDARD, CHARACTER, COLUMN / 2), "layout-dialogue"));
    }

    /** Paddings as the stylesheet writes them: px with one decimal. */
    private static List<Double> px(double... values) {
        return Arrays.stream(values).map(value -> Math.round(value * 10) / 10.0).boxed().toList();
    }

    /** Top, right and left padding of a class, in px. */
    private static List<Double> padding(String css, String styleClass) {
        Matcher m = Pattern.compile("-fx-padding: ([\\d.]+)px ([\\d.]+)px [\\d.]+px ([\\d.]+)px;")
                .matcher(rule(css, styleClass));
        assertTrue(m.find(), styleClass);
        return List.of(Double.parseDouble(m.group(1)), Double.parseDouble(m.group(2)),
                Double.parseDouble(m.group(3)));
    }

    private static String rule(String css, String styleClass) {
        int start = css.indexOf("." + styleClass + " {");
        assertTrue(start >= 0, styleClass);
        return css.substring(start, css.indexOf('}', start));
    }
}
