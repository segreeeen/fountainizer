package at.felixb.fountainizer.printer.pdf.pager;

import at.felixb.fountainizer.core.api.printer.page.Block;
import at.felixb.fountainizer.core.api.printer.page.Cell;
import at.felixb.fountainizer.core.api.printer.page.Column;
import at.felixb.fountainizer.core.api.printer.page.PageContent;
import at.felixb.fountainizer.core.api.printer.page.Row;
import at.felixb.fountainizer.core.api.printer.page.Width;
import at.felixb.fountainizer.core.api.types.TextEmphasis;

import org.apache.pdfbox.pdmodel.font.PDFont;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Prints pages that the caller of the printer adds ({@link PageContent}), laid out as the caller describes them. Each
 * page content starts on a new page. A column that fits is as wide as its widest text, the columns that fill share
 * the rest of the text column, and two columns are {@link #GAP} apart. A text is wrapped in the width of its cell.
 * A block stays on one page unless it is longer than a page; the empty lines before a block are left out at the top
 * of a page. The pages have no header, footer or page number.
 */
public class AddedPager extends AbstractPager<List<? extends PageContent>> {

    /** The space between two columns: two characters. */
    private static final String GAP = "  ";

    /** A piece of a printed line: a text at {@code x} in {@code font}, underlined or not. */
    private record Piece(String text, float x, PDFont font, boolean underlined) {
    }

    AddedPager(PagerController controller) throws IOException {
        super(controller);
    }

    @Override
    public void printContent(List<? extends PageContent> pages) throws IOException {
        boolean first = true;
        for (PageContent page : pages) {
            if (!first) {
                nextPage();
            }
            print(page);
            first = false;
        }
    }

    /** Prints one page content, from the top of the current page on. */
    private void print(PageContent page) throws IOException {
        float[] widths = widths(page);
        float[] starts = new float[widths.length];
        float x = getMarginLeft();
        for (int i = 0; i < widths.length; i++) {
            starts[i] = x;
            x += widths[i] + gap();
        }
        float top = getPageHeight() - getMarginTop();
        float y = top;
        boolean topOfPage = true;
        for (Block block : page.blocks()) {
            List<List<Piece>> lines = new ArrayList<>();
            for (Row row : block.rows()) {
                lines.addAll(lines(row, starts, widths));
            }
            if (lines.isEmpty()) {
                continue;
            }
            if (!topOfPage) {
                y -= block.spaceBefore() * getLineHeight();
                if (y - (lines.size() - 1) * getLineHeight() < getMarginBottom()) {
                    nextPage(); // the block does not fit: it starts on the next page, without the space before it
                    y = top;
                }
            }
            for (List<Piece> line : lines) {
                if (y < getMarginBottom()) { // a block longer than a page runs on
                    nextPage();
                    y = top;
                }
                for (Piece piece : line) {
                    print(piece, y);
                }
                y -= getLineHeight();
            }
            topOfPage = false;
        }
    }

    /**
     * The widths of the columns of {@code page}: a fitting one as wide as the widest line of the cells that lie in it
     * alone, the filling ones each an equal share of what is left of the text column.
     */
    private float[] widths(PageContent page) throws IOException {
        List<? extends Column> columns = page.columns();
        float[] widths = new float[columns.size()];
        for (Block block : page.blocks()) {
            for (Row row : block.rows()) {
                for (Cell cell : row.cells()) {
                    checkPlace(cell, columns.size());
                    if (cell.span() == 1 && columns.get(cell.column()).width() == Width.FIT) {
                        PDFont font = font(cell.emphasis());
                        for (String paragraph : cell.text().split("\n", -1)) {
                            widths[cell.column()] = Math.max(widths[cell.column()],
                                    width(printable(paragraph.strip()), font));
                        }
                    }
                }
            }
        }
        float used = gap() * (columns.size() - 1);
        int filling = 0;
        for (int i = 0; i < columns.size(); i++) {
            if (columns.get(i).width() == Width.FILL) {
                filling++;
            } else {
                used += widths[i];
            }
        }
        float share = filling == 0 ? 0 : Math.max(0, getPageWidth() - used) / filling;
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

    /** The printed lines of {@code row}: as many as its longest cell has, each with the pieces of all cells. */
    private List<List<Piece>> lines(Row row, float[] starts, float[] widths) throws IOException {
        List<List<Piece>> lines = new ArrayList<>();
        for (Cell cell : row.cells()) {
            float width = gap() * (cell.span() - 1);
            for (int i = cell.column(); i < cell.column() + cell.span(); i++) {
                width += widths[i];
            }
            PDFont font = font(cell.emphasis());
            boolean underlined = cell.emphasis().contains(TextEmphasis.UNDERLINE);
            List<String> texts = new ArrayList<>();
            for (String paragraph : cell.text().split("\n", -1)) {
                texts.addAll(wrap(printable(paragraph), font, width));
            }
            for (int i = 0; i < texts.size(); i++) {
                while (lines.size() <= i) {
                    lines.add(new ArrayList<>());
                }
                String text = texts.get(i);
                float free = width - width(text, font);
                float x = starts[cell.column()] + switch (cell.alignment()) {
                    case LEFT -> 0;
                    case CENTER -> free / 2;
                    case RIGHT -> free;
                };
                lines.get(i).add(new Piece(text, x, font, underlined));
            }
        }
        return lines;
    }

    /** The font of a text emphasised as {@code emphasis}. */
    private PDFont font(Set<TextEmphasis> emphasis) {
        boolean bold = emphasis.contains(TextEmphasis.BOLD);
        boolean italic = emphasis.contains(TextEmphasis.ITALIC);
        return bold ? (italic ? getBoldItalicFont() : getBoldFont()) : (italic ? getItalicFont() : getFont());
    }

    /**
     * {@code text} in lines no wider than {@code width}, broken between words; a word too long is broken in it. A
     * text as wide as the width fits, also when the sums of the widths differ in the last digits.
     */
    private List<String> wrap(String text, PDFont font, float maxWidth) throws IOException {
        float width = maxWidth + 0.01F;
        List<String> lines = new ArrayList<>();
        String line = "";
        for (String word : text.strip().split("\\s+")) {
            String longer = line.isEmpty() ? word : line + " " + word;
            if (width(longer, font) <= width) {
                line = longer;
                continue;
            }
            if (!line.isEmpty()) {
                lines.add(line);
            }
            line = word;
            while (line.length() > 1 && width(line, font) > width) {
                int cut = line.length() - 1;
                while (cut > 1 && width(line.substring(0, cut), font) > width) {
                    cut--;
                }
                lines.add(line.substring(0, cut));
                line = line.substring(cut);
            }
        }
        lines.add(line); // an empty paragraph is an empty line
        return lines;
    }

    private void print(Piece piece, float y) throws IOException {
        if (piece.text().isEmpty()) {
            return;
        }
        printString(piece.text(), piece.x(), y, piece.font(), getFontSize(), PagerController.STANDARD_TEXT_COLOR);
        if (piece.underlined()) {
            float under = y + getUnderLineDifference();
            underline(piece.x(), under, piece.x() + width(piece.text(), piece.font()), under);
        }
    }

    private float gap() throws IOException {
        return width(GAP, getFont());
    }

    private float width(String text, PDFont font) throws IOException {
        return font.getStringWidth(text) / 1000 * getFontSize();
    }
}
