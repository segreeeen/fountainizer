package at.felixb.fountainizer.printer.pdf.pager;

import at.felixb.fountainizer.core.api.parser.CharacterInfo;
import at.felixb.fountainizer.core.api.types.CharacterPageDetail;

import org.apache.pdfbox.pdmodel.font.PDFont;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Prints the character page, set plainly like the title page: the heading centered, bold, in capitals;
 * below it the characters as a list, each a block: its name in bold at the left margin, its takes ("84 Takes") at
 * the right margin; under it, the details chosen in the options ({@link CharacterPageDetail}) that are noted for it,
 * the name of each in italics and its text beside it, wrapped under itself. When any of them is printed, an empty
 * line stands between two characters; else the list is compact. A block is not split over two pages unless it is
 * longer than a page. No page numbers. The texts are in the language of the system (German or English).
 */
public class CharacterPager extends AbstractPager<List<? extends CharacterInfo>> {

	private final boolean german = CharacterPageText.german();

	/** One printed line of a block: at {@code x}, in {@code font}; a label in italics before it, or null. */
	private record Row(String label, String text, float x, PDFont font) {
	}

	CharacterPager(PagerController controller, Class<? extends AbstractPager<?>> type) throws IOException {
		super(controller);
		super.type = type;
	}

	@Override
	public void printContent(List<? extends CharacterInfo> characters) throws IOException {
		if (characters == null || characters.isEmpty()) {
			return;
		}
		Set<CharacterPageDetail> details = controller.options.characterPageDetails();
		boolean spaced = CharacterPageText.anyNoted(characters, details);
		float right = getMarginLeft() + getPageWidth();
		float top = getPageHeight() - getMarginTop();
		String heading = (german ? "Figuren" : "Characters").toUpperCase(Locale.ROOT);
		printString(heading, getMarginLeft() + (getPageWidth() - width(heading, getBoldFont())) / 2, top,
				getBoldFont(), getFontSize(), PagerController.STANDARD_TEXT_COLOR);
		float y = top - 2 * getLineHeight();
		boolean firstOnPage = true;
		float valueX = getMarginLeft() + labelWidth(details);
		for (CharacterInfo character : characters) {
			List<Row> block = block(character, details, right, valueX);
			if (!firstOnPage && spaced) {
				y -= getLineHeight(); // an empty line between two characters
			}
			if (!firstOnPage && y - (block.size() - 1) * getLineHeight() < getMarginBottom()) {
				nextPage();
				y = top;
			}
			for (int i = 0; i < block.size(); i++) {
				if (y < getMarginBottom()) { // a block longer than a page runs on
					nextPage();
					y = top;
				}
				Row row = block.get(i);
				if (row.label() != null) {
					print(row.label(), getMarginLeft(), y, getItalicFont());
				}
				print(row.text(), row.x(), y, row.font());
				if (i == 0) {
					String takes = takes(character);
					print(takes, right - width(takes, getFont()), y, getFont());
				}
				y -= getLineHeight();
			}
			firstOnPage = false;
		}
	}

	/** The lines of one character: its name (wrapped beside its takes), then its details. */
	private List<Row> block(CharacterInfo character, Set<CharacterPageDetail> details, float right, float valueX)
			throws IOException {
		List<Row> rows = new ArrayList<>();
		float nameWidth = right - getMarginLeft() - width(takes(character) + "  ", getFont());
		for (String line : wrap(character.getDisplayName(), getBoldFont(), nameWidth)) {
			rows.add(new Row(null, line, getMarginLeft(), getBoldFont()));
		}
		for (CharacterPageDetail detail : details) {
			String value = CharacterPageText.value(detail, character, german);
			if (value.isBlank()) {
				continue;
			}
			String label = CharacterPageText.label(detail, german) + ":";
			for (String paragraph : value.split("\n", -1)) {
				for (String line : wrap(paragraph, getFont(), right - valueX)) {
					rows.add(new Row(label, line, valueX, getFont()));
					label = null;
				}
			}
		}
		return rows;
	}

	/** Where the texts of the details start: after the widest of their names and a little space. */
	private float labelWidth(Set<CharacterPageDetail> details) throws IOException {
		float widest = 0;
		for (CharacterPageDetail detail : details) {
			widest = Math.max(widest, width(CharacterPageText.label(detail, german) + ":", getItalicFont()));
		}
		return widest + width("  ", getFont());
	}

	private static String takes(CharacterInfo character) {
		return character.getTakes() + (character.getTakes() == 1 ? " Take" : " Takes");
	}

	/** {@code text} in lines no wider than {@code width}, broken between words; a word too long is broken in it. */
	private List<String> wrap(String text, PDFont font, float width) throws IOException {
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

	private void print(String text, float x, float y, PDFont font) throws IOException {
		if (!text.isEmpty()) {
			printString(text, x, y, font, getFontSize(), PagerController.STANDARD_TEXT_COLOR);
		}
	}

	private float width(String text, PDFont font) throws IOException {
		return font.getStringWidth(text) / 1000 * getFontSize();
	}
}
