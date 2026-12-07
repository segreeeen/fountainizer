package at.hsol.fountainizer.printer.pdf;

import at.hsol.fountainizer.core.api.types.LineType;
import at.hsol.fountainizer.printer.pdf.content.LineTypeMarginDecorator;
import org.apache.pdfbox.pdmodel.common.PDRectangle;

/**
 * Where the PDF puts the lines of a script on the page, for programs that show a script like it is printed (the
 * editor indents its lines this way). All values are in points (1/72 inch) of the printed page.
 */
public final class PdfLayout {

    /** How a line is placed between its indents. */
    public enum Alignment { LEFT, CENTER, RIGHT }

    /**
     * The place of a line of one type in the text column.
     *
     * @param left      from the left edge of the text column
     * @param right     from the right edge of the text column
     * @param top       space above the line
     * @param alignment transitions are printed flush right, centered text and lyrics in the middle
     */
    public record Indent(float left, float right, float top, Alignment alignment) {
    }

    /** Width of a page: US Letter. */
    public static final float PAGE_WIDTH = PDRectangle.LETTER.getWidth();
    /** The text column: the page without its margins left and right. */
    public static final float COLUMN_WIDTH = PAGE_WIDTH - PdfPrinter.MARGIN_LEFT - PdfPrinter.MARGIN_RIGHT;
    /** Size of the script's font, Courier Prime. */
    public static final float FONT_SIZE = 12;
    /** Width of one character: Courier Prime is monospaced, every glyph 600 of 1000 units wide. */
    public static final float CHARACTER_WIDTH = FONT_SIZE * 600 / 1000;

    private PdfLayout() {
    }

    /** The indent of a line of {@code type}. */
    public static Indent indent(LineType type) {
        LineTypeMarginDecorator margins = LineTypeMarginDecorator.getFromLineType(type);
        Alignment alignment = type == LineType.TRANSITION ? Alignment.RIGHT // as StandardPager prints it
                : margins.isCentered() ? Alignment.CENTER : Alignment.LEFT;
        return new Indent(margins.getMarginLeft(), margins.getMarginRight(), margins.getMarginTop(), alignment);
    }
}
