package at.felixb.fountainizer.printer.pdf.pager;

import at.felixb.fountainizer.core.api.parser.*;
import at.felixb.fountainizer.core.api.types.CharacterLine;
import at.felixb.fountainizer.core.api.types.LineNumbers;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.core.api.types.PageLayout;
import at.felixb.fountainizer.core.api.types.Rgb;
import at.felixb.fountainizer.core.api.types.TextEmphasis;
import at.felixb.fountainizer.printer.pdf.content.PdfLineWrapper;
import at.felixb.fountainizer.printer.pdf.content.Paragraph;

import java.awt.*;
import java.io.IOException;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

public class StandardPager extends AbstractPager<Content> {
	/** How far the colour behind a marked name reaches beyond its letters, in points. */
	private static final float MARK_PADDING = 1F;

	private enum Dual {
		FIRST, SECOND
	}

	private final Integer fontSize;
	protected Dual currentDual = null;
	/** Whether the line being printed is set in italics as a whole: lyrics are. */
	private boolean italicLine;
	protected Float nextY = null;
	protected Float originalY;
	/** The script being printed: the entries of its title page stand in header and footer. */
	private Content script;
	/** How the names over a dialogue are set apart, read once per script. */
	private Set<TextEmphasis> characterStyle = Set.of();
	/** The marked characters and their colours, as {@link CharacterLine#colourOf} looks them up. */
	private Map<String, Rgb> marks = Map.of();
	/** The texts of a bar without the page number, the same on every page, by bar: left, center, right. */
	private final Map<PageLayout.HeaderFooter.Bar, String[]> fixedBars = new EnumMap<>(PageLayout.HeaderFooter.Bar.class);

	StandardPager(PagerController controller, Class<? extends AbstractPager<?>> type) throws IOException {
		super(controller);
		super.type = type;
		this.fontSize = null;
	}

	void nextLine(Paragraph p) throws IOException {
		if (p.getLinetype() == LineType.CHARACTER && p.getNumber() != null) {
			printTakeNumber(p.getNumber());
		}
		super.nextLine();
	}

	@Override
	public void printContent(Content parserContent) throws IOException {
        script = parserContent;
        characterStyle = controller.options.characterStyle();
        marks = CharacterLine.byName(controller.options.highlightedCharacters());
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
			// a take has its number where the line of its character ends, beside the second column of a dual dialogue
			if (rs == lines.getFirst() && p.getNumber() != null && p.getLinetype() != LineType.CHARACTER) {
				printNumber(p);
			}
			setColor(null);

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
			if (p.getLinetype() == LineType.CHARACTER) {
				formats = formats.stream().map(this::characterStyled).toList();
				markNames(formats, super.xPos + p.getMarginLeft());
			}
			float currentLineWidth = 0f;
			for (StylizedTextPart rf : formats) {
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
	 * Puts the colour of each marked character ({@code Options#highlightedCharacters()}) behind its name in the row
	 * {@code styled} of a line over a dialogue, with its extension, before the text is printed over it. The row begins
	 * at {@code x}.
	 */
	private void markNames(List<? extends StylizedTextPart> styled, float x) throws IOException {
		if (marks.isEmpty()) {
			return;
		}
		String text = styled.stream().map(StylizedTextPart::getText).collect(Collectors.joining());
		float bottom = getFont().getFontDescriptor().getDescent() / 1000 * getFontSize();
		float top = getFont().getFontDescriptor().getAscent() / 1000 * getFontSize();
		for (CharacterLine.Speaker speaker : CharacterLine.speakers(text)) {
			Optional<Rgb> colour = CharacterLine.colourOf(speaker.name(), marks);
			if (colour.isEmpty()) {
				continue;
			}
			float from = x + widthUpTo(styled, speaker.start()) - MARK_PADDING;
			float to = x + widthUpTo(styled, speaker.end()) + MARK_PADDING;
			fillRectangle(from, yPos + bottom - MARK_PADDING, to - from, top - bottom + 2 * MARK_PADDING,
					color(colour.get()));
		}
	}

	/** The width of the first {@code length} characters of {@code parts}, each in its own font. */
	private float widthUpTo(List<? extends StylizedTextPart> parts, int length) throws IOException {
		float width = 0;
		int left = length;
		for (StylizedTextPart part : parts) {
			if (left <= 0) {
				break;
			}
			String text = part.getText().substring(0, Math.min(left, part.getText().length()));
			width += PagerUtils.selectFont(this, part, italicLine).getStringWidth(text) / 1000 * getFontSize();
			left -= text.length();
		}
		return width;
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
	 * text column; in the right one as its mirror image, beginning as far from the right edge of the paper as the left
	 * one ends from the left edge.
	 */
	private void printBeside(String number, PageLayout.NumberPlace place) throws IOException {
		float width = textWidth(number);
		if (place.side() != PageLayout.NumberSide.RIGHT) {
			printString(number, getMarginLeft() - width - place.gap(), yPos, getFont(), getFontSize(), getColor());
		}
		if (place.side() != PageLayout.NumberSide.LEFT) {
			printString(number, getAbsoluteWidth() - getMarginLeft() + place.gap(), yPos, getFont(), getFontSize(),
					getColor());
		}
	}

	/** {@code part} of a line over a dialogue, set apart as the options say ({@code Options#characterStyle()}). */
	private StylizedTextPart characterStyled(StylizedTextPart part) {
		if (characterStyle.isEmpty()) {
			return part;
		}
		return new StyledPart(part, characterStyle.contains(TextEmphasis.BOLD),
				characterStyle.contains(TextEmphasis.ITALIC), characterStyle.contains(TextEmphasis.UNDERLINE));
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

	/** The number of a take: beside the second column of a dual dialogue, else where the layout places it. */
	private void printTakeNumber(String number) throws IOException {
		if (currentDual == Dual.SECOND) {
			printString(number, getMarginLeft() + (getPageWidth() / 2) + 30 - textWidth(number), yPos, getFont(),
					getFontSize(), getColor());
		} else {
			printBeside(number, controller.options.pageLayout().numberPlace(LineType.CHARACTER));
		}
	}

	/**
	 * Prints header, footer and the page number on a finished page of the script; the title and character pages have
	 * their own pagers, without them. The page number stands centered below the text unless header or footer take its
	 * place ({@link PageLayout.HeaderFooter#replacesPageNumber()}).
	 */
	@Override
	protected void finishPage() throws IOException {
		PageLayout.HeaderFooter bars = controller.options.pageLayout().headerFooter();
		// the header above the text column, the footer below it, each a gap away
		if (bars.prints(PageLayout.HeaderFooter.Bar.HEADER)) {
			printBar(bars, PageLayout.HeaderFooter.Bar.HEADER,
					getPageHeight() - getMarginTop() + PageLayout.HeaderFooter.GAP + bars.lineBelow());
		}
		if (bars.prints(PageLayout.HeaderFooter.Bar.FOOTER)) {
			printBar(bars, PageLayout.HeaderFooter.Bar.FOOTER, getMarginBottom() - PageLayout.HeaderFooter.GAP
					- bars.lineAbove() - PageLayout.HeaderFooter.HEIGHT);
		}
		if (controller.options.printPageNumber() && !bars.replacesPageNumber()) {
			String number = Integer.toString(document.getNumberOfPages());
			printString(number, (getAbsoluteWidth() / 2) - (textWidth(number) / 2), getMarginBottom() - getLineHeight(),
					getFont(), getFontSize(), getColor());
		}
	}

	/**
	 * Prints {@code bar} with its bottom edge at {@code bottom}: its background, the lines on its edges and its
	 * texts at the left, centered and at the right, as {@link PageLayout.HeaderFooter#row} shortened them.
	 */
	private void printBar(PageLayout.HeaderFooter bars, PageLayout.HeaderFooter.Bar bar, float bottom)
			throws IOException {
		float left = getMarginLeft();
		float width = getPageWidth();
		float top = bottom + PageLayout.HeaderFooter.HEIGHT;
		if (bars.background() != null) {
			fillRectangle(left, bottom, width, PageLayout.HeaderFooter.HEIGHT, color(bars.background()));
		}
		if (bars.lineBelow() > 0) {
			fillRectangle(left, bottom - bars.lineBelow(), width, bars.lineBelow(), Color.BLACK);
		}
		if (bars.lineAbove() > 0) {
			fillRectangle(left, top, width, bars.lineAbove(), Color.BLACK);
		}
		float capHeight = getFont().getFontDescriptor().getCapHeight();
		float capitals = (capHeight > 0 ? capHeight : 600) / 1000 * getFontSize();
		// the capitals in the middle of the bar
		float baseline = bottom + (PageLayout.HeaderFooter.HEIGHT - capitals) / 2;
		String[] texts = barTexts(bars, bar, width);
		printBarText(texts[0], left + PageLayout.HeaderFooter.PADDING, baseline);
		printBarText(texts[1], left + (width - textWidth(texts[1])) / 2, baseline);
		printBarText(texts[2], left + width - PageLayout.HeaderFooter.PADDING - textWidth(texts[2]), baseline);
	}

	/**
	 * The texts of {@code bar} on this page as the font can print them: left, center, right. A bar without the page
	 * number is the same on every page and is worked out once.
	 */
	private String[] barTexts(PageLayout.HeaderFooter bars, PageLayout.HeaderFooter.Bar bar, float width) {
		String[] fixed = fixedBars.get(bar);
		if (fixed != null) {
			return fixed;
		}
		PageLayout.HeaderFooter.Row row = bars.row(bar, script, controller.options.scriptName(),
				document.getNumberOfPages(), controller.options.printPageNumber(), width);
		String[] texts = {printable(row.left()), printable(row.center()), printable(row.right())};
		boolean withPageNumber = bars.fields().entrySet().stream().anyMatch(entry -> entry.getKey().bar() == bar
				&& entry.getValue() == PageLayout.HeaderFooter.Field.PAGE_NUMBER);
		if (!withPageNumber) {
			fixedBars.put(bar, texts);
		}
		return texts;
	}

	private void printBarText(String text, float x, float baseline) throws IOException {
		if (!text.isEmpty()) {
			printString(text, x, baseline, getFont(), getFontSize(), Color.BLACK);
		}
	}

}
