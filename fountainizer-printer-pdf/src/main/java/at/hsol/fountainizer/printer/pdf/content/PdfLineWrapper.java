package at.hsol.fountainizer.printer.pdf.content;

import at.hsol.fountainizer.core.api.parser.Line;
import at.hsol.fountainizer.core.api.parser.StylizedText;
import at.hsol.fountainizer.core.api.types.HeadingType;
import at.hsol.fountainizer.core.api.types.LineType;
import java.util.LinkedList;

public class PdfLineWrapper implements Line {
    private final Line line;

    public PdfLineWrapper(Line line) {
        this.line = line;
    }

    public LinkedList<Paragraph> getParagraphForPDF() {
        LineTypeMarginDecorator margins = LineTypeMarginDecorator.getFromLineType(this.line.getLineType());
        boolean lyrics = this.line.getLineType() == LineType.LYRICS;
        if (lyrics && isInDialogueBlock(this.line)) {
            // sung by a character: printed in the dialogue column, not centered on the page
            margins = LineTypeMarginDecorator.DIALOGUE;
        }
        if (getText() != null) {
            Paragraph p = new Paragraph(this.line.getRichString());
            p.setLinetype(this.line.getLineType());
            p.setUppercase(margins.isUppercase());
            p.setUnderlined(margins.isUnderlined());
            p.setCentered(margins.isCentered());
            float marginBottom = margins.getMarginBottom();
            if (lyrics && nextSkippingComments(this.line) != null
                    && nextSkippingComments(this.line).getLineType() == LineType.LYRICS) {
                marginBottom = 0F; // the lines of one song stay together
            }
            p.setMargin(margins.getMarginTop(), margins.getMarginLeft(), margins.getMarginRight(), marginBottom);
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

    private static Line prevSkippingComments(Line l) {
        Line p = l.hasPrev() ? l.getPrev() : null;
        while (p != null && p.getLineType() == LineType.COMMENT) {
            p = p.hasPrev() ? p.getPrev() : null;
        }
        return p;
    }

    private static Line nextSkippingComments(Line l) {
        Line n = l.hasNext() ? l.getNext() : null;
        while (n != null && n.getLineType() == LineType.COMMENT) {
            n = n.hasNext() ? n.getNext() : null;
        }
        return n;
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
}
