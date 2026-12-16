package at.felixb.fountainizer.printer.html;

import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.core.api.types.PageLayout;
import at.felixb.fountainizer.core.api.types.Rgb;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * The page layout of the options as CSS: size and padding of a page, and margins and alignment of every element of
 * the script, like the PDF prints them. Points of the print are px at 96 dpi here (1 pt = 4/3 px).
 */
final class HtmlPageLayout {

    /** The elements of the script that have a spacing of their own, in the order of their rules. */
    private static final Set<LineType> ELEMENTS = Collections.unmodifiableSet(EnumSet.of(LineType.HEADING,
            LineType.ACTION, LineType.CHARACTER, LineType.PARENTHETICAL, LineType.DIALOGUE, LineType.TRANSITION,
            LineType.CENTERED, LineType.LYRICS));
    private static final double PX_PER_POINT = HtmlPages.PX_PER_POINT;
    /** The bottom of the page number, in pt below the end of the text: a line of 12 pt and a little. */
    private static final float PAGE_NUMBER_BELOW_TEXT = 12 * 1.2F + 3;
    private static final Map<LineType, String> SELECTORS = Map.of(
            LineType.HEADING, "p.heading",
            LineType.ACTION, "p.action",
            LineType.CHARACTER, "p.character",
            LineType.PARENTHETICAL, "p.parenthetical",
            LineType.DIALOGUE, "p.dialogue",
            LineType.TRANSITION, "p.transition",
            LineType.CENTERED, "p.centered",
            LineType.LYRICS, "p.lyrics");

    /** A spacing worked out for one column, such as one scaled down for a dual dialogue. */
    record Scaled(float left, float right, float before, float after, PageLayout.Alignment alignment)
            implements PageLayout.Spacing {
    }

    private HtmlPageLayout() {
    }

    /**
     * The CSS of {@code layout}; it comes after style.css. Same specificity as the rules there ({@code .page p}),
     * so it wins; the rules for songs ({@code p.lyrics.song-continues}) stay stronger.
     */
    static String css(PageLayout layout) {
        StringBuilder css = new StringBuilder();
        PageLayout.Margins margins = layout.margins();
        css.append(String.format(Locale.ROOT, ".page { width: %s; height: %s; padding: %s %s %s %s; }%n",
                px(layout.paperWidth()), px(layout.paperHeight()),
                px(margins.top()), px(margins.right()), px(margins.bottom()), px(margins.left())));
        // the page number centered in the bottom margin, a line below the text, as in the PDF
        css.append(String.format(Locale.ROOT, ".page-number { position: absolute; left: 0; right: 0; bottom: %s; "
                + "text-align: center; font-size: 12pt; line-height: 1; }%n",
                px(Math.max(0, margins.bottom() - PAGE_NUMBER_BELOW_TEXT))));
        css.append(bars(layout.headerFooter(), margins));
        // the title page: the title at a third of the page
        css.append(String.format(Locale.ROOT, ".page.titlepage .titlepage_main { margin-top: %s; }%n",
                px(Math.max(0, layout.paperHeight() / 3 - margins.top()))));
        for (LineType type : ELEMENTS) {
            css.append(rule(SELECTORS.get(type), layout.spacing(type)));
        }
        // sung by a character: in the dialogue column, as the PDF prints it
        css.append(rule("p.lyrics.in-dialogue", layout.spacing(LineType.DIALOGUE)));
        css.append("p.lyrics.song-continues { margin-bottom: 0; }\n");
        return css.toString();
    }

    /**
     * Header and footer of the pages of the script, as the PDF prints them: bars as wide as the text column in the
     * top and the bottom margin, their lines outside them, and their texts at the left, centered and at the right.
     * The texts come shortened already ({@link HtmlHeaderFooter#row}).
     */
    private static String bars(PageLayout.HeaderFooter bars, PageLayout.Margins margins) {
        String background = bars.background() == null ? "transparent" : hex(bars.background());
        return String.format(Locale.ROOT, ".page-bar { position: absolute; left: %s; right: %s; height: %s; "
                        + "box-sizing: content-box; border-top: %s solid black; border-bottom: %s solid black; "
                        + "background: %s; font-size: 12pt; line-height: 1; }%n"
                        + ".page-header { top: %s; }%n"
                        + ".page-footer { bottom: %s; }%n"
                        + ".page-bar span { position: absolute; top: %s; white-space: pre; }%n"
                        + ".page-bar-left { left: %s; }%n"
                        + ".page-bar-center { left: 50%%; transform: translateX(-50%%); }%n"
                        + ".page-bar-right { right: %s; }%n",
                px(margins.left()), px(margins.right()), px(HtmlHeaderFooter.HEIGHT),
                px(bars.lineAbove()), px(bars.lineBelow()), background,
                px(margins.top() - HtmlHeaderFooter.space(bars)), px(margins.bottom() - HtmlHeaderFooter.space(bars)),
                px(HtmlHeaderFooter.INSET), px(HtmlHeaderFooter.PADDING),
                px(HtmlHeaderFooter.PADDING));
    }

    private static String rule(String selector, PageLayout.Spacing spacing) {
        return String.format(Locale.ROOT, "%s { %s }%n", selector, declarations(spacing));
    }

    /** The CSS declarations of {@code spacing}: its margins and its alignment. */
    static String declarations(PageLayout.Spacing spacing) {
        return String.format(Locale.ROOT, "margin: %s %s %s %s; text-align: %s;",
                px(spacing.before()), px(spacing.right()), px(spacing.after()), px(spacing.left()),
                spacing.alignment().name().toLowerCase(Locale.ROOT));
    }

    /** {@code colour} as {@code #rrggbb}. */
    static String hex(Rgb colour) {
        return String.format(Locale.ROOT, "#%02x%02x%02x", colour.red(), colour.green(), colour.blue());
    }

    private static String px(float points) {
        return String.format(Locale.ROOT, "%.2fpx", points * PX_PER_POINT);
    }
}
