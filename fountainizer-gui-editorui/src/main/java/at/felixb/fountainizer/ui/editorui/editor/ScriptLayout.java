package at.felixb.fountainizer.ui.editorui.editor;

import at.felixb.fountainizer.core.api.parser.Content;
import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.extension.CustomLineType;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.printer.pdf.PdfLayout;
import at.felixb.fountainizer.ui.editorui.settings.PageSetup;
import at.felixb.fountainizer.ui.editorui.settings.ScriptPageLayout;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * The screenplay layout of the editor: every line is indented as the PDF prints it. Only display: the
 * indents are paddings of the paragraphs, the text itself gets no spaces.
 * <p>
 * The indents come from the page layout of the print ({@link ScriptPageLayout}), in points of a page where one
 * character is {@link PdfLayout#CHARACTER_WIDTH} wide; they are turned into characters of the editor's font, so the
 * editor wraps where the print does. The space before an element is added to the small space above headings.
 */
public final class ScriptLayout {

    private static final String PREFIX = "layout-";
    /** Style class of the last line: the empty space below the text is its bottom padding. */
    static final String END = "script-end";
    /** The line types that are indented; the others (title page, empty lines …) are not. */
    private static final Set<LineType> LAID_OUT = EnumSet.of(LineType.HEADING, LineType.CHARACTER,
            LineType.DIALOGUE, LineType.PARENTHETICAL, LineType.TRANSITION, LineType.ACTION, LineType.LYRICS,
            LineType.CENTERED);

    /**
     * Space above a heading in the editor, in characters of its font: 6 px at 100 % (the print has 15 pt, too much
     * between editor lines); it grows with the zoom.
     */
    private static final double HEADING_SPACE = 2.0 / 3;

    private ScriptLayout() {
    }

    /** The style class of a paragraph of this type, or null if it has no layout. */
    static String styleClassOf(LineType type) {
        return type == null || !LAID_OUT.contains(type) ? null : PREFIX + type.name().toLowerCase(Locale.ROOT);
    }

    /**
     * The layout class of every line of the text, by line number; null for lines without one.
     *
     * @param lineCount lines of the text: the parser leaves out some lines (comments), they get none
     */
    public static List<String> lineClasses(Content parsed, int lineCount) {
        String[] classes = new String[lineCount];
        for (Line line : parsed) { // a loop: by the position of each line in the text
            int lineNr = line.getLineNr();
            if (lineNr >= 0 && lineNr < lineCount) {
                classes[lineNr] = CustomTypeStyles.typeOf(line).map(CustomTypeStyles::layoutClass)
                        .orElseGet(() -> styleClassOf(line.getLineType()));
            }
        }
        return new ArrayList<>(Arrays.asList(classes));
    }

    /**
     * The stylesheet of the layout for an editor.
     *
     * @param layout         the page layout of the print
     * @param characterWidth width of one character of the editor's font, in px
     * @param available      width the text of a line can have in the editor, in px
     */
    static String css(ScriptPageLayout layout, double characterWidth, double available) {
        return css(layout, characterWidth, available, -1, List.of());
    }

    /**
     * The stylesheet of the layout, with the space below the last line ({@link #END}) and the layout of the types of
     * lines that parser extensions add.
     *
     * @param endSpace    height of the space in px; negative: no rules for it
     * @param customTypes the types of the active parser extensions
     */
    static String css(ScriptPageLayout layout, double characterWidth, double available, double endSpace,
                      List<CustomLineType> customTypes) {
        double scale = characterWidth / PdfLayout.CHARACTER_WIDTH; // px per point of the print
        // a wide editor keeps the column of the print; a narrow one wraps earlier, the indents stay
        double beyondColumn = Math.max(0, available - layout.columnWidth() * scale);
        StringBuilder css = new StringBuilder();
        for (LineType type : LAID_OUT) { // a loop: the rules of each type share the measures above
            double space = type == LineType.HEADING ? HEADING_SPACE * characterWidth : 0;
            appendRules(css, styleClassOf(type), layout.spacing(type), space, scale, beyondColumn, endSpace);
        }
        for (CustomLineType type : customTypes) {
            appendRules(css, CustomTypeStyles.layoutClass(type), PageSetup.spacing(layout, type), 0, scale,
                    beyondColumn, endSpace);
        }
        if (endSpace >= 0) {
            css.append(endSpaceCss(endSpace));
        }
        return css.toString();
    }

    /**
     * The rules of the lines of the class {@code styleClass}: their indents, the space above them and their
     * alignment.
     *
     * @param space        added to the space above the lines, in px
     * @param scale        px of the editor per point of the print
     * @param beyondColumn how much wider the editor is than the column of the print, in px
     */
    private static void appendRules(StringBuilder css, String styleClass, ScriptPageLayout.Spacing indent, double space,
                                    double scale, double beyondColumn, double endSpace) {
        double top = indent.before() * scale + space;
        double right = beyondColumn + indent.right() * scale;
        double left = indent.left() * scale;
        css.append(".script-editor .").append(styleClass).append(" {\n")
                .append(padding(top, right, 0, left))
                .append("    -fx-text-alignment: ").append(indent.alignment().name().toLowerCase(Locale.ROOT))
                .append(";\n}\n");
        if (endSpace >= 0) { // one -fx-padding for all four sides: the last line needs its indents too
            css.append(".script-editor .").append(styleClass).append('.').append(END).append(" {\n")
                    .append(padding(top, right, endSpace, left)).append("}\n");
        }
    }

    /** Where the name of a character line starts, from the start of the text, in px (for its take number). */
    static double characterIndent(ScriptPageLayout layout, double characterWidth) {
        return layout.spacing(LineType.CHARACTER).left() * characterWidth / PdfLayout.CHARACTER_WIDTH;
    }

    /** The space above a character line, in px, as in {@link #css}. */
    static double characterTop(ScriptPageLayout layout, double characterWidth) {
        return layout.spacing(LineType.CHARACTER).before() * characterWidth / PdfLayout.CHARACTER_WIDTH;
    }

    /**
     * The size of the text and of the line numbers.
     *
     * @param textSize       of the script, in px
     * @param lineNumberSize of the line numbers, in px
     */
    static String fontCss(double textSize, double lineNumberSize) {
        return String.format(Locale.ROOT, ".script-editor .text,%n.script-editor .take-number {%n"
                + "    -fx-font-size: %.2fpx;%n}%n"
                + ".script-editor .lineno {%n    -fx-font-size: %.2fpx;%n}%n", textSize, lineNumberSize);
    }

    /** The space below the last line, for a line without layout (and when the layout is off). */
    static String endSpaceCss(double endSpace) {
        return ".script-editor ." + END + " {\n" + padding(0, 0, endSpace, 0) + "}\n";
    }

    private static String padding(double top, double right, double bottom, double left) {
        return String.format(Locale.ROOT, "    -fx-padding: %.1fpx %.1fpx %.1fpx %.1fpx;%n", top, right, bottom, left);
    }
}
