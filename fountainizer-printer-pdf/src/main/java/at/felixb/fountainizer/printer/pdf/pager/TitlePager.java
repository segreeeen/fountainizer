package at.felixb.fountainizer.printer.pdf.pager;

import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.StylizedText;
import at.felixb.fountainizer.core.api.parser.StylizedTextPart;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.printer.pdf.content.Paragraph;
import at.felixb.fountainizer.printer.pdf.content.PdfLineWrapper;

import org.apache.pdfbox.pdmodel.font.PDFont;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Prints the title page as screenplays have it: the title centered at a third of the page, in capitals
 * and bold; credit, author(s) and source centered below it, an empty line between them; contact, notes and copyright
 * at the bottom left, draft date at the bottom right, both ending at the bottom margin. Everything keeps to the
 * margins of the page layout. The lines of one entry (one key with its value lines) share their
 * {@link Line#getLineTypeNumber()}; entries are kept apart by an empty line.
 */
public class TitlePager extends AbstractPager<Map<LineType, List<Line>>> {

	/** The title starts at a third of the page, from the top. */
	private static final float TITLE_POSITION = 1.0f / 3.0f;

	TitlePager(PagerController controller, Class<? extends AbstractPager<?>> type) throws IOException {
		super(controller);
		this.type = type;
		this.fontSize = null;
	}

	@Override
	public void printContent(Map<LineType, List<Line>> page) throws IOException {
		float y = getPageHeight() * (1 - TITLE_POSITION);
		List<List<StylizedText>> title = entries(page.get(LineType.TITLEPAGE_TITLE), true);
		for (List<StylizedText> entry : title) {
			y = printCentered(entry, y, true);
		}
		List<List<StylizedText>> centered = entries(page.get(LineType.TITLEPAGE_CENTERED), false);
		for (List<StylizedText> entry : centered) {
			if (!title.isEmpty() || entry != centered.getFirst()) {
				y -= getLineHeight(); // an empty line before it
			}
			y = printCentered(entry, y, false);
		}
		printAtBottom(lines(entries(page.get(LineType.TITLEPAGE_LEFT), false)), false);
		printAtBottom(lines(entries(page.get(LineType.TITLEPAGE_RIGHT), false)), true);
	}

	/**
	 * The entries of one place, each as its lines (wrapped to the width between the margins); the lines of the
	 * title in capitals.
	 */
	private List<List<StylizedText>> entries(List<Line> lines, boolean capitals) throws IOException {
		List<List<StylizedText>> entries = new ArrayList<>();
		if (lines == null) {
			return entries;
		}
		Integer entryNumber = null;
		for (Line line : lines) {
			if (entryNumber == null || line.getLineTypeNumber() != entryNumber) {
				entries.add(new ArrayList<>());
				entryNumber = line.getLineTypeNumber();
			}
			for (Paragraph paragraph : new PdfLineWrapper(line, controller.options.pageLayout()).getParagraphForPDF()) {
				paragraph.setMargin(0, 0, 0, 0); // the whole width between the margins of the page
				paragraph.setUppercase(capitals);
				paragraph.initForPager(this);
				entries.getLast().addAll(paragraph.getLines());
			}
		}
		return entries;
	}

	/** All lines of the entries, with an empty line (null) between two entries. */
	private static List<StylizedText> lines(List<List<StylizedText>> entries) {
		List<StylizedText> lines = new ArrayList<>();
		for (List<StylizedText> entry : entries) {
			if (!lines.isEmpty()) {
				lines.add(null);
			}
			lines.addAll(entry);
		}
		return lines;
	}

	/** Prints the lines centered between the margins, the first at {@code y}; gives where the next line goes. */
	private float printCentered(List<StylizedText> lines, float y, boolean bold) throws IOException {
		float center = getMarginLeft() + getPageWidth() / 2.0f;
		for (StylizedText line : lines) {
			print(line, center - width(line, bold) / 2.0f, y, bold);
			y -= getLineHeight();
		}
		return y;
	}

	/** Prints the lines at the left or the right margin, the last one on the bottom margin; null is an empty line. */
	private void printAtBottom(List<StylizedText> lines, boolean right) throws IOException {
		float y = getMarginBottom() + (lines.size() - 1) * getLineHeight();
		for (StylizedText line : lines) {
			if (line != null) {
				float x = right ? getMarginLeft() + getPageWidth() - width(line, false) : getMarginLeft();
				print(line, x, y, false);
			}
			y -= getLineHeight();
		}
	}

	private void print(StylizedText line, float x, float y, boolean bold) throws IOException {
		for (StylizedTextPart part : line.getStylizedTextParts()) {
			float width = width(part, bold);
			printString(part.getText(), x, y, font(part, bold), getFontSize(), PagerController.STANDARD_TEXT_COLOR);
			if (part.isUnderline()) {
				underline(x, y + getUnderLineDifference(), x + width, y + getUnderLineDifference());
			}
			x += width;
		}
	}

	private float width(StylizedText line, boolean bold) throws IOException {
		float width = 0;
		for (StylizedTextPart part : line.getStylizedTextParts()) {
			width += width(part, bold);
		}
		return width;
	}

	private float width(StylizedTextPart part, boolean bold) throws IOException {
		return font(part, bold).getStringWidth(part.getText()) / 1000 * getFontSize();
	}

	/** The font of the part; bold if {@code bold} (the title), whatever the part says. */
	private PDFont font(StylizedTextPart part, boolean bold) {
		if (!bold) {
			return PagerUtils.selectFont(this, part);
		}
		return part.isItalic() ? getBoldItalicFont() : getBoldFont();
	}
}
