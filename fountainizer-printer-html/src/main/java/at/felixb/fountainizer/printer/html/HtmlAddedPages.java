package at.felixb.fountainizer.printer.html;

import at.felixb.fountainizer.core.api.printer.page.Block;
import at.felixb.fountainizer.core.api.printer.page.Cell;
import at.felixb.fountainizer.core.api.printer.page.Column;
import at.felixb.fountainizer.core.api.printer.page.PageContent;
import at.felixb.fountainizer.core.api.printer.page.Row;
import at.felixb.fountainizer.core.api.printer.page.Width;
import at.felixb.fountainizer.core.api.types.TextEmphasis;

import j2html.tags.DomContent;
import j2html.tags.specialized.DivTag;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static j2html.TagCreator.div;
import static j2html.TagCreator.em;
import static j2html.TagCreator.span;
import static j2html.TagCreator.strong;
import static j2html.TagCreator.text;
import static j2html.TagCreator.u;

/**
 * Sets the pages that the caller of the printer adds ({@link PageContent}), as the PDF prints them. Each page content
 * starts on a new page. A column that fits is as wide as its widest text, the columns that fill share the rest of the
 * text column, and two columns are {@link #GAP} characters apart. Widths are counted in characters, as the font is
 * monospaced. The texts are wrapped here, and every printed line is a row of its own, so that a block longer than a
 * page can be broken between two lines. A block stays on one page unless it is longer than a page; the empty lines
 * before a block are left out at the top of a page.
 */
final class HtmlAddedPages {

    /** The space between two columns, in characters. */
    static final int GAP = 2;

    /** The cells of one printed line, each with its line of text. */
    private record Line(List<DomContent> cells) {
    }

    private HtmlAddedPages() {
    }

    /**
     * The pages of {@code contents}, each a {@code div.page.addedpage}.
     *
     * @param width  the width of the text column in px
     * @param height the height of the text column in px
     */
    static List<DomContent> pages(List<? extends PageContent> contents, double width, double height) {
        int characters = HtmlPages.charactersIn(width);
        int linesPerPage = Math.max(1, (int) Math.floor(height / HtmlPages.LINE_HEIGHT + 1e-6));
        List<DomContent> pages = new ArrayList<>();
        for (PageContent content : contents) {
            pages.addAll(pages(content, characters, linesPerPage));
        }
        return pages;
    }

    private static List<DomContent> pages(PageContent content, int characters, int linesPerPage) {
        int[] widths = widths(content, characters);
        String grid = grid(content.columns(), widths);
        List<DomContent> pages = new ArrayList<>();
        DivTag page = div().withClass("added");
        int used = 0;
        for (Block block : content.blocks()) {
            List<Line> lines = new ArrayList<>();
            for (Row row : block.rows()) {
                lines.addAll(lines(row, widths));
            }
            if (lines.isEmpty()) {
                continue;
            }
            int space = used == 0 ? 0 : block.spaceBefore();
            if (used > 0 && used + space + lines.size() > linesPerPage) {
                pages.add(page(page)); // the block does not fit: it starts on the next page, without the space
                page = div().withClass("added");
                used = 0;
                space = 0;
            }
            DivTag part = part(space, grid);
            used += space;
            for (Line line : lines) {
                if (used >= linesPerPage) { // a block longer than a page runs on
                    page.with(part);
                    pages.add(page(page));
                    page = div().withClass("added");
                    part = part(0, grid);
                    used = 0;
                }
                part.with(div(line.cells().toArray(DomContent[]::new)).withClass("added-line"));
                used++;
            }
            page.with(part);
        }
        pages.add(page(page));
        return pages;
    }

    /** A block, or the part of one on a page, with {@code space} empty lines before it. */
    private static DivTag part(int space, String grid) {
        String style = "--added-columns: " + grid + ";";
        if (space > 0) {
            style += " margin-top: " + String.format(Locale.ROOT, "%.1f", space * 1.3) + "em;";
        }
        return div().withClass("added-block").withStyle(style);
    }

    private static DomContent page(DivTag added) {
        return div(added).withClass("page addedpage");
    }

    /**
     * The widths of the columns in characters: a fitting one as wide as the widest line of the cells that lie in it
     * alone, the filling ones each an equal share of what is left of {@code characters}.
     */
    static int[] widths(PageContent content, int characters) {
        List<? extends Column> columns = content.columns();
        int[] widths = new int[columns.size()];
        for (Block block : content.blocks()) {
            for (Row row : block.rows()) {
                for (Cell cell : row.cells()) {
                    checkPlace(cell, columns.size());
                    if (cell.span() == 1 && columns.get(cell.column()).width() == Width.FIT) {
                        for (String paragraph : cell.text().split("\n", -1)) {
                            widths[cell.column()] = Math.max(widths[cell.column()], paragraph.strip().length());
                        }
                    }
                }
            }
        }
        int used = GAP * (columns.size() - 1);
        int filling = 0;
        for (int i = 0; i < columns.size(); i++) {
            if (columns.get(i).width() == Width.FILL) {
                filling++;
            } else {
                used += widths[i];
            }
        }
        int share = filling == 0 ? 0 : Math.max(1, (characters - used) / filling);
        for (int i = 0; i < columns.size(); i++) {
            if (columns.get(i).width() == Width.FILL) {
                widths[i] = share;
            }
        }
        return widths;
    }

    /** Throws if {@code cell} does not lie within the {@code columns} columns of its page. */
    private static void checkPlace(Cell cell, int columns) {
        if (cell.span() < 1 || cell.column() < 0 || cell.column() + cell.span() > columns) {
            throw new IllegalArgumentException("A cell in column " + cell.column() + " across " + cell.span()
                    + " columns does not fit a page with " + columns + " columns: " + cell.text());
        }
    }

    /** The CSS grid of the columns: a fitting one its width in characters, the filling ones a share of the rest. */
    private static String grid(List<? extends Column> columns, int[] widths) {
        List<String> tracks = new ArrayList<>();
        for (int i = 0; i < columns.size(); i++) {
            tracks.add(columns.get(i).width() == Width.FIT ? widths[i] + "ch" : "minmax(0, 1fr)");
        }
        return String.join(" ", tracks);
    }

    /** The printed lines of {@code row}: as many as its longest cell has, each with the pieces of all cells. */
    private static List<Line> lines(Row row, int[] widths) {
        List<Line> lines = new ArrayList<>();
        for (Cell cell : row.cells()) {
            int width = -GAP;
            for (int i = cell.column(); i < cell.column() + cell.span(); i++) {
                width += widths[i] + GAP;
            }
            List<String> texts = wrap(cell.text(), Math.max(1, width));
            for (int i = 0; i < texts.size(); i++) {
                while (lines.size() <= i) {
                    lines.add(new Line(new ArrayList<>()));
                }
                lines.get(i).cells().add(cell(cell, texts.get(i)));
            }
        }
        return lines;
    }

    /** One line of {@code cell}: {@code text} in the columns of the cell, aligned and emphasised as it says. */
    private static DomContent cell(Cell cell, String text) {
        DomContent content = text(text);
        if (cell.emphasis().contains(TextEmphasis.UNDERLINE)) {
            content = u(content);
        }
        if (cell.emphasis().contains(TextEmphasis.ITALIC)) {
            content = em(content);
        }
        if (cell.emphasis().contains(TextEmphasis.BOLD)) {
            content = strong(content);
        }
        return span(content).withClass("added-cell").withStyle("grid-column: " + (cell.column() + 1) + " / span "
                + cell.span() + "; text-align: " + cell.alignment().name().toLowerCase(Locale.ROOT) + ";");
    }

    /**
     * {@code text} in lines of at most {@code width} characters ({@link HtmlPages#wrap}), without the spaces at the
     * breaks; {@code \n} starts a new line, and an empty text is one empty line.
     */
    static List<String> wrap(String text, int width) {
        List<String> lines = new ArrayList<>();
        for (String paragraph : text.split("\n", -1)) {
            String stripped = paragraph.strip();
            int from = 0;
            for (int at : HtmlPages.wrap(stripped, width)) {
                lines.add(stripped.substring(from, at).stripTrailing());
                from = at;
            }
            lines.add(stripped.substring(from).stripTrailing());
        }
        return lines;
    }
}
