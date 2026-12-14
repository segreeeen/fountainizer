package at.felixb.fountainizer.printer.pdf.pager;

import at.felixb.fountainizer.core.api.parser.*;
import at.felixb.fountainizer.core.api.types.LineNumbers;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.core.api.types.PageLayout;
import at.felixb.fountainizer.core.api.types.TextEmphasis;
import at.felixb.fountainizer.printer.pdf.content.PdfLineWrapper;
import at.felixb.fountainizer.printer.pdf.content.Paragraph;

import java.awt.*;
import java.io.IOException;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.Set;

public class StandardPager extends AbstractPager<Content> {
	private enum Dual {
		FIRST, SECOND
	}

	private final Integer fontSize;
	protected Dual currentDual = null;
	/** Whether the line being printed is set in italics as a whole: lyrics are. */
	private boolean italicLine;
	protected Float nextY = null;
	protected Float originalY;

	StandardPager(PagerController controller, Class<? extends AbstractPager<?>> type) throws IOException {
		super(controller);
		super.type = type;
		this.fontSize = null;
	}

	void nextLine(Paragraph p) throws IOException {
		if (controller.options.printTakeNumber() && p.getLinetype() == LineType.CHARACTER) {
			printTakeNumber(p.getLineTypeNumber());
		}
		super.nextLine();
	}

	@Override
	public void printContent(Content parserContent) throws IOException {
        LineNumbers numbers = LineNumbers.of(parserContent, controller.options.numbered());
        for (int i = 0; i < parserContent.getLineCount(); i++) {
            Line line = parserContent.get(i);
            if (line.getLineType() == LineType.COMMENT) {
                continue; // comments are not printed
            }
            PdfLineWrapper pdfLine = new PdfLineWrapper(line, controller.options.pageLayout());
            LinkedList<Paragraph> paragraphs = pdfLine.getParagraphForPDF();
            if (paragraphs != null && !paragraphs.isEmpty()) {
                paragraphs.getFirst().setNumber(numbers.of(line).orElse(null));
            }
            if (paragraphs != null) {
                for (Paragraph p : paragraphs) {
                    printParagraph(p);
                }
            }
        }
	}

	public void printParagraph(Paragraph p) throws IOException {

		// go to next line, if this is a newline
		if (p.getLinetype() == LineType.EMPTY) {
			super.nextLine();
			return;
		}

		// if this line is a character, we don't want the dialogue to be split
		// over two pages, so we check if there is enough space for at least 3
		// more lines. if there isn't we get next page
		if (p.getLinetype() == LineType.CHARACTER && !p.isDualDialogue()) {
			if (super.yExceeded(getLineHeight() * 3)) {
				nextPage();
			}
		}

		// space before the element; not at the top of a page
		if (p.getMarginTop() > 0 && super.yPos < super.getPageHeight() - super.getMarginTop()) {
			super.yPos -= p.getMarginTop();
		}

		if (super.yExceeded()) {
			nextPage();
		}

		// take care of dual dialogues
		if (p.isDualDialogue()) {
			setDualDialogue(p);
			remarginDual(p);
		}

		// initializes a list of lines with strings fitting the width of the
		// actualPageWidth()
		p.initForPager(this);

		List<StylizedText> lines = p.getLines();

		for (StylizedText rs : lines) {
			if (rs == lines.getFirst() && p.getNumber() != null) {
				printNumber(p);
			}
			setColor(null);
			if (p.getLinetype() == LineType.CHARACTER && super.controller.options.customCharacterScript()) {
				if (speaksCustomCharacter(p.getRichString().getRawText(), controller.options.getCustomCharacter())) {
					setColor(Color.RED);
				}
			}

			if (p.getLinetype() == LineType.PAGEBREAK) {
				super.nextPage();
				continue;
			}

			float stringWith = PagerUtils.stringWidth(this, rs);

			// the line is printed at xPos + the left margin of the paragraph
			if (p.getAlignment() == PageLayout.Alignment.CENTER) {
				super.xPos = getMarginLeft() + (p.getActualPageWidth() - stringWith) / 2;
			} else if (p.getAlignment() == PageLayout.Alignment.RIGHT) {
				super.xPos = getMarginLeft() + p.getActualPageWidth() - stringWith;
			}

			List<? extends StylizedTextPart> formats = rs.getStylizedTextParts();
			italicLine = p.getLinetype() == LineType.LYRICS;
			float currentLineWidth = 0f;
			for (StylizedTextPart part : formats) {
				StylizedTextPart rf = p.getLinetype() == LineType.CHARACTER ? characterStyled(part) : part;
				if (rf.isUnderline()) { // underline line if underlined
					printLeftAligned(rf, super.xPos + currentLineWidth + p.getMarginLeft(), super.yPos, true);
				} else {
					printLeftAligned(rf, super.xPos + currentLineWidth + p.getMarginLeft(), super.yPos);
				}
				currentLineWidth += PagerUtils.formatWidth(this, rf);
			}
			// return yPos to position if left (first) dialogue was longer than
			// right (second)
			if (nextY != null && p.getLinetype() == LineType.DIALOGUE && nextY < yPos) {
				yPos = nextY;
				nextY = null;
				currentDual = null;
				originalY = null;
			} else {
				nextLine(p);
			}
		}

		super.finishLine(p.getMarginBottom()); // finish paragraph

	}

	/**
	 * True if the character line ("ROBERT (V.O.)", "ALICE + BOB") contains the chosen character, compared without
	 * extension and case.
	 */
	static boolean speaksCustomCharacter(String characterLine, String customCharacter) {
		if (characterLine == null || customCharacter == null || customCharacter.isBlank()) {
			return false;
		}
		String wanted = customCharacter.trim();
		for (String speaker : characterLine.split("\\+")) {
			int parPos = speaker.indexOf('(');
			String name = (parPos > -1 ? speaker.substring(0, parPos) : speaker).trim();
			if (name.equalsIgnoreCase(wanted)) {
				return true;
			}
		}
		return false;
	}

	@Override
	public int getFontSize() {
		if (fontSize != null) {
			return fontSize;
		} else {
			return PagerController.STANDARD_FONT_SIZE;
		}
	}

	protected void setDualDialogue(Paragraph p) {
		if (p.getLinetype() == LineType.CHARACTER) {
			if (currentDual == null) {
				originalY = super.yPos;
				currentDual = Dual.FIRST;
			} else if (currentDual == Dual.FIRST) {
				nextY = yPos;
				super.yPos = originalY;
				originalY = null;
				currentDual = Dual.SECOND;
			}
		}
	}

	protected void remarginDual(Paragraph p) {
		if (currentDual == Dual.FIRST) {
			p.setMarginLeft(getDualValue(getMarginLeft() + p.getMarginLeft()) - 40);
			p.setMarginRight(getPageWidth() / 2);
		} else if (currentDual == Dual.SECOND) {
			p.setMarginLeft(getDualValue(getMarginLeft() + p.getMarginLeft()));
			p.setMarginRight(p.getActualPageWidth());
		}
	}

	private float getDualValue(Float f) {
		if (currentDual == Dual.FIRST) {
			return (f / 2);
		} else if (currentDual == Dual.SECOND) {
			return (getPageWidth() / 2) + (f / 2);
		} else {
			throw new IllegalStateException(
					"\nIt's not really possible to get here.\nHow am I supposed to help you?!\nI have nooo Idea what you did.");
		}
	}

	protected void printLeftAligned(StylizedTextPart rowPart, float x, float y) throws IOException {
		super.printString(rowPart.getText(), x, y, PagerUtils.selectFont(this, rowPart, italicLine), getFontSize(),
				getColor());
	}

	protected void printLeftAligned(StylizedTextPart rowPart, float x, float y, boolean underlined) throws IOException {
		super.printString(rowPart.getText(), x, y, PagerUtils.selectFont(this, rowPart, italicLine), getFontSize(),
				getColor());
		super.underline(x, y + super.getUnderLineDifference(), x + PagerUtils.formatWidth(this, rowPart),
				y + super.getUnderLineDifference());
	}

	/** The number of a paragraph beside its first row, where the page layout places the numbers of its type. */
	private void printNumber(Paragraph p) throws IOException {
		printBeside(p.getNumber(), controller.options.pageLayout().numberPlace(p.getLinetype()));
	}

	/**
	 * {@code number} on the current row in the margins {@code place} names: in the left one ending its gap before the
	 * text column, in the right one beginning its gap after it.
	 */
	private void printBeside(String number, PageLayout.NumberPlace place) throws IOException {
		float width = getFont().getStringWidth(number) / 1000 * getFontSize();
		if (place.side() != PageLayout.NumberSide.RIGHT) {
			printString(number, getMarginLeft() - width - place.gap(), yPos, getFont(), getFontSize(), getColor());
		}
		if (place.side() != PageLayout.NumberSide.LEFT) {
			printString(number, getMarginLeft() + getPageWidth() + place.gap(), yPos, getFont(), getFontSize(),
					getColor());
		}
	}

	/** {@code part} of a line over a dialogue, set apart as the options say ({@code Options#characterStyle()}). */
	private StylizedTextPart characterStyled(StylizedTextPart part) {
		Set<TextEmphasis> style = controller.options.characterStyle();
		if (style.isEmpty()) {
			return part;
		}
		return new StyledPart(part, style.contains(TextEmphasis.BOLD), style.contains(TextEmphasis.ITALIC),
				style.contains(TextEmphasis.UNDERLINE));
	}

	/** A part of a line with emphasis added to its own. */
	private record StyledPart(StylizedTextPart part, boolean bold, boolean italic, boolean underline)
			implements StylizedTextPart {
		@Override public String getText() { return part.getText(); }
		@Override public boolean isBold() { return bold || part.isBold(); }
		@Override public boolean isItalic() { return italic || part.isItalic(); }
		@Override public boolean isUnderline() { return underline || part.isUnderline(); }
		@Override public boolean isComment() { return part.isComment(); }
	}

	private void printTakeNumber(Integer lineNr) throws IOException {
		if (controller.options.printTakeNumber()) {
			if (currentDual != null && currentDual == Dual.SECOND) {
				float nrWidth = getFont().getStringWidth(lineNr.toString()) / 1000 * getFontSize();
				printString(lineNr.toString(), getMarginLeft() + (getPageWidth() / 2) + 30 - nrWidth, yPos, getFont(),
						getFontSize(), getColor());
			} else {
				printBeside(lineNr.toString(), controller.options.pageLayout().numberPlace(LineType.CHARACTER));
			}
		}
	}

}
