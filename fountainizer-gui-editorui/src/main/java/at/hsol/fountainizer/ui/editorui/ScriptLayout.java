package at.hsol.fountainizer.ui.editorui;

import at.hsol.fountainizer.core.api.parser.Content;
import at.hsol.fountainizer.core.api.parser.Line;
import at.hsol.fountainizer.core.api.types.LineType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The screenplay layout of the editor (spec, 4.11): every line is indented as the PDF prints it. Only display: the
 * indents are paddings of the paragraphs, the text itself gets no spaces.
 * <p>
 * The values are the ones of fountainizer-printer-pdf ({@code LineTypeMarginDecorator}, {@code PdfPrinter}), in
 * points of a page in Courier 12 pt, where one character is 7.2 pt wide. That package is not exported, so they are
 * repeated here; they are turned into characters of the editor's font, so the editor wraps where the print does.
 */
final class ScriptLayout {

    /** How a line is placed in the text column. */
    enum Alignment { LEFT, CENTER, RIGHT }

    /** Indents in points of the print. */
    record Indent(double left, double right, Alignment alignment) {
    }

    /** Width of one character of Courier 12 pt in points. */
    static final double PRINT_CHARACTER_WIDTH = 7.2;
    /** The text column of the print: a US Letter page (612 pt) less the margins left (80 pt) and right (40 pt). */
    static final double PRINT_COLUMN_WIDTH = 612 - 80 - 40;
    private static final String PREFIX = "layout-";

    private static final Map<LineType, Indent> INDENTS = new EnumMap<>(LineType.class);

    static {
        INDENTS.put(LineType.HEADING, new Indent(80, 0, Alignment.LEFT));
        INDENTS.put(LineType.CHARACTER, new Indent(0, 0, Alignment.LEFT));
        INDENTS.put(LineType.DIALOGUE, new Indent(40, 80, Alignment.LEFT));
        INDENTS.put(LineType.PARENTHETICAL, new Indent(20, 0, Alignment.LEFT));
        INDENTS.put(LineType.TRANSITION, new Indent(0, 40, Alignment.RIGHT));
        INDENTS.put(LineType.ACTION, new Indent(0, 40, Alignment.LEFT));
        INDENTS.put(LineType.LYRICS, new Indent(0, 0, Alignment.CENTER));
        INDENTS.put(LineType.CENTERED, new Indent(0, 0, Alignment.CENTER));
    }

    /** Space above a heading in the editor, in px (the print has 15 pt, too much between editor lines). */
    private static final double HEADING_SPACE = 6;

    private ScriptLayout() {
    }

    /** The indent of a line type; none for the types that are not indented (title page, empty lines …). */
    static Indent indent(LineType type) {
        return type == null ? null : INDENTS.get(type);
    }

    /** The style class of a paragraph of this type, or null if it has no layout. */
    static String styleClassOf(LineType type) {
        return indent(type) == null ? null : PREFIX + type.name().toLowerCase(Locale.ROOT);
    }

    /**
     * The layout class of every line of the text, by line number; null for lines without one.
     *
     * @param lineCount lines of the text: the parser leaves out some lines (comments), they get none
     */
    static List<String> lineClasses(Content parsed, int lineCount) {
        String[] classes = new String[lineCount];
        for (Line line : parsed) {
            int lineNr = line.getLineNr();
            if (lineNr >= 0 && lineNr < lineCount) {
                classes[lineNr] = styleClassOf(line.getLineType());
            }
        }
        return new ArrayList<>(Arrays.asList(classes));
    }

    /**
     * The stylesheet of the layout for an editor.
     *
     * @param characterWidth width of one character of the editor's font, in px
     * @param available      width the text of a line can have in the editor, in px
     */
    static String css(double characterWidth, double available) {
        double scale = characterWidth / PRINT_CHARACTER_WIDTH; // px per point of the print
        // a wide editor keeps the column of the print; a narrow one wraps earlier, the indents stay
        double beyondColumn = Math.max(0, available - PRINT_COLUMN_WIDTH * scale);
        StringBuilder css = new StringBuilder();
        INDENTS.forEach((type, indent) -> {
            double top = type == LineType.HEADING ? HEADING_SPACE : 0;
            css.append(".script-editor .").append(styleClassOf(type)).append(" {\n")
                    .append(String.format(Locale.ROOT, "    -fx-padding: %.1fpx %.1fpx 0px %.1fpx;%n",
                            top, beyondColumn + indent.right() * scale, indent.left() * scale))
                    .append("    -fx-text-alignment: ").append(indent.alignment().name().toLowerCase(Locale.ROOT))
                    .append(";\n}\n");
        });
        return css.toString();
    }
}
