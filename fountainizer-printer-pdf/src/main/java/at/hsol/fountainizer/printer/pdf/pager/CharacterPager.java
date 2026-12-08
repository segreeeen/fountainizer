package at.hsol.fountainizer.printer.pdf.pager;

import at.hsol.fountainizer.core.api.parser.CharacterInfo;
import org.apache.pdfbox.pdmodel.font.PDFont;

import java.io.IOException;
import java.util.List;
import java.util.Locale;

/**
 * Prints the character page (spec, 6.9), set plainly like the title page: the heading centered, bold, in capitals;
 * below it a table of name and takes, the takes flush right at the right margin; a thin line under the column heads,
 * which come again on every following page. No page numbers. The texts are in the language of the system (German or
 * English).
 */
public class CharacterPager extends AbstractPager<List<? extends CharacterInfo>> {

	private final boolean german = Locale.getDefault().getLanguage().equals(Locale.GERMAN.getLanguage());

	CharacterPager(PagerController controller, Class<? extends AbstractPager<?>> type) throws IOException {
		super(controller);
		super.type = type;
	}

	@Override
	public void printContent(List<? extends CharacterInfo> characters) throws IOException {
		if (characters == null || characters.isEmpty()) {
			return;
		}
		float right = getMarginLeft() + getPageWidth();
		float y = getPageHeight() - getMarginTop();
		String heading = (german ? "Figuren" : "Characters").toUpperCase(Locale.ROOT);
		printString(heading, getMarginLeft() + (getPageWidth() - width(heading, getBoldFont())) / 2, y, getBoldFont(),
				getFontSize(), PagerController.STANDARD_TEXT_COLOR);
		y -= 2 * getLineHeight();
		y = printHeads(right, y);
		for (CharacterInfo character : characters) {
			if (y < getMarginBottom()) {
				nextPage();
				y = printHeads(right, getPageHeight() - getMarginTop());
			}
			print(character.getDisplayName(), getMarginLeft(), y, getFont());
			printRight(Integer.toString(character.getTakes()), right, y, getFont());
			y -= getLineHeight();
		}
	}

	/** The heads of the columns and a thin line under them; gives where the first row goes. */
	private float printHeads(float right, float y) throws IOException {
		print("Name", getMarginLeft(), y, getItalicFont());
		printRight("Takes", right, y, getItalicFont());
		float line = y - getLineHeight() / 3;
		underline(getMarginLeft(), line, right, line);
		return y - getLineHeight() * 1.4f;
	}

	private void print(String text, float x, float y, PDFont font) throws IOException {
		printString(text, x, y, font, getFontSize(), PagerController.STANDARD_TEXT_COLOR);
	}

	private void printRight(String text, float right, float y, PDFont font) throws IOException {
		print(text, right - width(text, font), y, font);
	}

	private float width(String text, PDFont font) throws IOException {
		return font.getStringWidth(text) / 1000 * getFontSize();
	}
}
