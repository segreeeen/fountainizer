package at.felixb.fountainizer.printer.pdf.content;

import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.StylizedText;
import at.felixb.fountainizer.core.api.parser.extension.CustomLineType;
import at.felixb.fountainizer.core.api.types.HeadingType;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.core.api.types.PageLayout;

import java.util.LinkedList;
import java.util.Optional;
import java.util.Set;

public class PdfLineWrapper implements Line {
    private final Line line;
    /** The elements of the script that have a spacing of their own in the layout. */
    private static final Set<LineType> ELEMENTS = Set.of(LineType.HEADING, LineType.ACTION, LineType.CHARACTER,
            LineType.PARENTHETICAL, LineType.DIALOGUE, LineType.TRANSITION, LineType.CENTERED, LineType.LYRICS);

    private final PageLayout layout;

    /** A line printed with {@code layout}: the elements of the script take their spacing from it. */
    public PdfLineWrapper(Line line, PageLayout layout) {
        this.line = line;
        this.layout = layout;
    }

    public LinkedList<Paragraph> getParagraphForPDF() {
        LineType type = this.line.getLineType();
        boolean lyrics = type == LineType.LYRICS;
        if (getText() != null) {
            Paragraph p = new Paragraph(this.line.getRichString());
            p.setLinetype(type);
            p.setUppercase(LineTypeMarginDecorator.uppercase(type));
            if (ELEMENTS.contains(type) || type == LineType.CUSTOM) {
                // sung by a character: printed in the dialogue column, not centered on the page
                PageLayout.Spacing spacing = lyrics && isInDialogueBlock(this.line)
                        ? layout.spacing(LineType.DIALOGUE) : layout.spacing(this.line);
                float after = spacing.after();
                if (lyrics && nextSkippingComments(this.line) != null
                        && nextSkippingComments(this.line).getLineType() == LineType.LYRICS) {
                    after = 0F; // the lines of one song stay together
                }
                p.setAlignment(spacing.alignment());
                p.setMargin(spacing.before(), spacing.left(), spacing.right(), after);
            } else {
                LineTypeMarginDecorator margins = LineTypeMarginDecorator.getFromLineType(type);
                p.setCentered(margins.isCentered());
                p.setMargin(margins.getMarginTop(), margins.getMarginLeft(), margins.getMarginRight(),
                        margins.getMarginBottom());
            }
            LinkedList<Paragraph> linkedList = new LinkedList<>();
            p.setLineTypeNumber(getLineTypeNumber());
            p.setDualDialogue(isDualDialogue());
            linkedList.add(p);
            return linkedList;
        }
        LinkedList<Paragraph> paragraphs = new LinkedList<>();
        paragraphs.add(Paragraph.getEmptyParagraph());
        return paragraphs;
    }

    /**
     * True if {@code l} follows a character, dialogue or parenthetical, with only lyrics (and comments) in between.
     */
    static boolean isInDialogueBlock(Line l) {
        Line prev = prevSkippingComments(l);
        while (prev != null && prev.getLineType() == LineType.LYRICS) {
            prev = prevSkippingComments(prev);
        }
        if (prev == null) {
            return false;
        }
        LineType t = prev.getLineType();
        return t == LineType.CHARACTER || t == LineType.DIALOGUE || t == LineType.PARENTHETICAL;
    }

    /** The line before {@code l}, passing over lines that are never printed: notes, sections and synopses. */
    private static Line prevSkippingComments(Line l) {
        Line p = l.hasPrev() ? l.getPrev() : null;
        while (p != null && isHidden(p)) {
            p = p.hasPrev() ? p.getPrev() : null;
        }
        return p;
    }

    /** The line after {@code l}, passing over lines that are never printed: notes, sections and synopses. */
    private static Line nextSkippingComments(Line l) {
        Line n = l.hasNext() ? l.getNext() : null;
        while (n != null && isHidden(n)) {
            n = n.hasNext() ? n.getNext() : null;
        }
        return n;
    }

    /** Whether {@code line} is never printed and does not count as a neighbour: a note, a section or a synopsis. */
    private static boolean isHidden(Line line) {
        LineType type = line.getLineType();
        return type == LineType.COMMENT || type == LineType.SECTION || type == LineType.SYNOPSIS;
    }

    public LineType getLineType() {
        return this.line.getLineType();
    }

    public HeadingType getHeadingType() {
        return this.line.getHeadingType();
    }

    public int getLineNr() {
        return this.line.getLineNr();
    }

    public boolean emptyText() {
        return this.line.emptyText();
    }

    public boolean isDualDialogue() {
        return this.line.isDualDialogue();
    }

    public int getLineTypeNumber() {
        return this.line.getLineTypeNumber();
    }

    public String getText() {
        return this.line.getText();
    }

    public Line getPrev() {
        return this.line.getPrev();
    }

    public Line getNext() {
        return this.line.getNext();
    }

    public boolean hasNext() {
        return this.line.hasNext();
    }

    public boolean hasPrev() {
        return this.line.hasPrev();
    }

    public StylizedText getRichString() {
        return this.line.getRichString();
    }

    @Override
    public String getPlainText() {
        return this.line.getPlainText();
    }

    @Override
    public Optional<String> getSceneNumber() {
        return line.getSceneNumber();
    }

    @Override
    public int getSectionLevel() {
        return line.getSectionLevel();
    }

    @Override
    public Optional<String> getNumber() {
        return line.getNumber();
    }

    @Override
    public Optional<CustomLineType> getCustomType() {
        return line.getCustomType();
    }
}
