package at.felixb.fountainizer.parser;

import at.felixb.fountainizer.core.api.parser.StylizedText;
import at.felixb.fountainizer.core.api.parser.StylizedTextPart;
import at.felixb.fountainizer.core.api.parser.extension.InlineMarkup;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Stack;

/**
 * @author Lukas Theis
 */
public class EmphasizedText implements StylizedText {

	private List<EmphasizedTextPart> formattings;
	private final String rawText;

	@Override
	public List<? extends StylizedTextPart> getStylizedTextParts() {
		return formattings;
	}

	private EmphasizedText(LinkedList<EmphasizedTextPart> formattings) {
		this.formattings = formattings;
		this.rawText = null;
	}

	/**
	 * {@code rawText} with its emphasis, and with {@code markups} of extensions, in the order
	 * they are tried where two could start.
	 */
	static EmphasizedText withMarkups(String rawText, List<InlineMarkup> markups) {
		return new EmphasizedText(rawText, markups);
	}

	/** Private, so {@code new EmphasizedText(text, null)} keeps meaning the constructor below. */
	private EmphasizedText(String rawText, List<InlineMarkup> markups) {
		this.rawText = rawText;
		this.formattings = parse(rawText, markups);
	}

	EmphasizedText(String rawText, EmphasizedTextPart formattedText) {
		formattings = new LinkedList<>();
		this.rawText = rawText;

		if (formattedText == null) {
			formattings = parse(rawText);
		} else {
			formattedText.setText(rawText);
			formattings.add(formattedText);
		}

	}

	/** Makes every part bold, italic or underlined where {@code true}, keeping the emphasis it has. */
	void emphasizeAll(boolean bold, boolean italic, boolean underline) {
		for (EmphasizedTextPart part : formattings) {
			if (bold) {
				part.setBold(true);
			}
			if (italic) {
				part.setItalic(true);
			}
			if (underline) {
				part.setUnderline(true);
			}
		}
	}

	@Override
	public EmphasizedText substring(int beginIndex, int endIndex) {
		LinkedList<EmphasizedTextPart> formattings = new LinkedList<>();

		int i = 0;

		EmphasizedTextPart currentFormat = this.formattings.getFirst();
		String currentString = currentFormat.getText();
		String newString = "";
		while (i < endIndex) {
			newString = "";
			if (i + currentString.length() < beginIndex) {
				// do nothing
			} else if (i + currentString.length() < endIndex) {
				if (i < beginIndex) {
					newString = (currentString.substring(beginIndex - i));
				} else {
					newString = (currentString);
				}
				formattings.add(currentFormat.cloneWithNewText(newString));
			} else if (i + currentString.length() >= endIndex) {
				if (i < beginIndex) {
					newString = (currentString.substring(beginIndex - i, endIndex - i));
				} else {
					newString = (currentString.substring(0, endIndex - i));
				}
				formattings.add(currentFormat.cloneWithNewText(newString));
			}
			i = i + currentString.length();
			if (currentFormat != this.formattings.getLast()) {
				currentFormat = this.formattings.get(this.formattings.indexOf(currentFormat) + 1);
				currentString = currentFormat.getText();

			} else {
				i = endIndex;
			}

		}

		return new EmphasizedText(formattings);
	}

	/** A potential emphasis marker ({@code *}, {@code **}, {@code ***} or {@code _}) at a position in the text. */
	private record Marker(int pos, EmphasisIndicator indicator) {
		int length() {
			return indicator.skip + 1;
		}
	}

	LinkedList<EmphasizedTextPart> parse(String rawText) {
		return parse(rawText, List.of());
	}

	/**
	 * The parts of {@code rawText}. Markup of extensions is found first and its marks are taken out; then emphasis is
	 * paired over the whole text as always; last, the parts are split where markup starts and ends. So emphasis can
	 * be around markup and inside it. Text in hidden markup is not a part at all.
	 */
	LinkedList<EmphasizedTextPart> parse(String rawText, List<InlineMarkup> markups) {
		// 0) Find the markup of extensions, and take its marks out: markupAt tells what markup each character is in.
		List<InlineMarkup> markupAt = new ArrayList<>(rawText.length());
		String withoutMarks = markups.isEmpty() ? rawText : withoutMarks(rawText, markups, markupAt);
		char[] text = withoutMarks.toCharArray();

		// 1) Find all potential markers. A backslash before * or _ makes it plain text and is not printed itself; two
		//    backslashes before them print one, and the mark after them counts. The marks are looked for in scan,
		//    where escaped characters and the backslashes that are not printed are blanked out.
		boolean[] dropped = new boolean[text.length];
		char[] scan = escaped(text, dropped);
		List<Marker> markers = new ArrayList<>();
		for (int pos = 0; pos < scan.length; pos++) {
			if (scan[pos] == '*' || scan[pos] == '_') {
				Marker m = new Marker(pos, checkStyle(pos, scan));
				markers.add(m);
				pos += m.length() - 1;
			}
		}

		// 2) Pair them. The rule is: what has been opened last has to be closed first (LIFO). A marker that
		//    closes the one on top of the stack pairs with it, otherwise it may open a new one.
		//    Like in Markdown, an opening marker must be followed and a closing marker preceded by a
		//    non-whitespace character. Markers that end up without a partner are plain text, as in Fountain
		//    ("5 * 3 * 2" stays as it is).
		Stack<Marker> open = new Stack<>();
		Map<Integer, Marker> paired = new HashMap<>(); // position -> marker, for markers that have a partner
		for (Marker m : markers) {
			boolean canClose = m.pos > 0 && !Character.isWhitespace(text[m.pos - 1]);
			boolean canOpen = m.pos + m.length() < text.length && !Character.isWhitespace(text[m.pos + m.length()]);

			if (canClose && !open.isEmpty() && open.peek().indicator.pairsWith(m.indicator)) {
				Marker opener = open.pop();
				paired.put(opener.pos, opener);
				paired.put(m.pos, m);
			} else if (canOpen) {
				open.push(m);
			}
		}

		// 3) Build the parts. Paired markers switch emphasis on and off, everything else is text.
		LinkedList<EmphasizedTextPart> formats = new LinkedList<>();
		Stack<EmphasisIndicator> active = new Stack<>();
		StringBuilder current = new StringBuilder();

		InlineMarkup currentMarkup = null; // the markup the text in current is in
		int pos = 0;
		while (pos < text.length) {
			Marker m = paired.get(pos);
			if (m == null) {
				InlineMarkup here = markupAt.isEmpty() ? null : markupAt.get(pos);
				if (here != currentMarkup) {
					if (!current.isEmpty()) {
						add(formats, current.toString(), emphasesOf(active), currentMarkup);
						current.setLength(0);
					}
					currentMarkup = here;
				}
				if (!dropped[pos]) {
					current.append(text[pos]);
				}
				pos++;
				continue;
			}

			if (!current.isEmpty()) {
				add(formats, current.toString(), emphasesOf(active), currentMarkup);
				current.setLength(0);
			}
			if (!active.isEmpty() && active.peek().pairsWith(m.indicator)) {
				active.pop();
			} else {
				active.push(m.indicator);
			}
			pos += m.length();
		}

		// the last part may be empty, after a closing mark, as it always was; it is then in no markup
		add(formats, current.toString(), emphasesOf(active), current.isEmpty() ? null : currentMarkup);
		if (formats.isEmpty()) {
			formats.add(new EmphasizedTextPart("", List.of())); // a text always has a part, if only hidden text
		}
		return formats;
	}

	/** Adds a part with {@code text}; with the style of {@code markup}, if there is one, and none if it is hidden. */
	private static void add(List<EmphasizedTextPart> formats, String text, List<Emphasis> emphases,
							InlineMarkup markup) {
		if (markup != null && markup.style() == InlineMarkup.Style.HIDDEN) {
			return;
		}
		EmphasizedTextPart part = new EmphasizedTextPart(text, emphases);
		if (markup != null) {
			part.applyMarkup(markup);
		}
		formats.add(part);
	}

	/**
	 * {@code rawText} without the marks of {@code markups}, from left to right: where an opening mark has a closing
	 * one after it, the text between is in that markup, and does not nest. Fills {@code markupAt} with the markup of
	 * each character of the result, null for none.
	 */
	private static String withoutMarks(String rawText, List<InlineMarkup> markups, List<InlineMarkup> markupAt) {
		StringBuilder result = new StringBuilder(rawText.length());
		int pos = 0;
		scan:
		while (pos < rawText.length()) {
			for (InlineMarkup markup : markups) {
				if (rawText.startsWith(markup.open(), pos)) {
					int start = pos + markup.open().length();
					int closeAt = rawText.indexOf(markup.close(), start);
					if (closeAt >= 0) {
						result.append(rawText, start, closeAt);
						for (int i = start; i < closeAt; i++) {
							markupAt.add(markup);
						}
						pos = closeAt + markup.close().length();
						continue scan;
					}
				}
			}
			result.append(rawText.charAt(pos));
			markupAt.add(null);
			pos++;
		}
		return result.toString();
	}

	/**
	 * {@code text} for the search of marks: a * or _ after a backslash becomes a character that is no mark, and that
	 * backslash, which is not printed, too; so does the first of two backslashes before a * or _, which prints the
	 * second. Sets {@code dropped} where a backslash is not printed.
	 */
	private static char[] escaped(char[] text, boolean[] dropped) {
		char[] scan = text.clone();
		for (int pos = 0; pos + 1 < text.length; pos++) {
			if (text[pos] != '\\') {
				continue;
			}
			if (text[pos + 1] == '\\' && pos + 2 < text.length && isMark(text[pos + 2])) {
				dropped[pos] = true;
				scan[pos] = NO_MARK;
				pos++; // the second backslash is printed, and escapes nothing
			} else if (isMark(text[pos + 1])) {
				dropped[pos] = true;
				scan[pos] = NO_MARK;
				scan[pos + 1] = NO_MARK;
				pos++;
			}
		}
		return scan;
	}

	/** Stands for a character in the search of marks that is neither a mark nor white space. */
	private static final char NO_MARK = '\u0000';

	private static boolean isMark(char c) {
		return c == '*' || c == '_';
	}

	private static LinkedList<Emphasis> emphasesOf(Stack<EmphasisIndicator> active) {
		return new LinkedList<>(active.stream().map(EmphasisIndicator::getEmphasis).toList());
	}


	private EmphasisIndicator checkStyle(int pos, char[] array) {
		char atPos0 = safeGet(pos, array);
		char atPos1 = safeGet(pos + 1, array);
		char atPos2 = safeGet(pos + 2, array);

        EmphasisIndicator emphasis = EmphasisIndicator.get("" + atPos0 + atPos1 + atPos2);
		if (emphasis == EmphasisIndicator.NONE) {
			emphasis = EmphasisIndicator.get("" + atPos0 + atPos1);
		}

		if (emphasis == EmphasisIndicator.NONE) {
			emphasis = EmphasisIndicator.get("" + atPos0);
		}

		return emphasis;
	}

	private char safeGet(int pos, char[] array) {
		if (pos >= 0 && pos < array.length) {
			return array[pos];
		}
		return '\0'; // or any other default value or action
	}

	public enum Emphasis {
		ITALIC, BOLD, BITALIC, UNDERLINED, NONE
	}

    private enum EmphasisIndicator {
        ITALIC(0, Emphasis.ITALIC),
        BOLD(1, Emphasis.BOLD),
        BITALIC(2, Emphasis.BITALIC),
        UNDERLINED(0, Emphasis.UNDERLINED),
        NONE(0, Emphasis.NONE);

        final int skip;
        private Emphasis emphasis;

        EmphasisIndicator(int val, Emphasis emphasis) {
            this.skip = val;
            this.emphasis = emphasis;
        }

        static EmphasisIndicator get(String styleCode) {
            return switch (styleCode) {
                case "*" -> ITALIC;
                case "**" -> BOLD;
                case "***" -> BITALIC;
                case "_" -> UNDERLINED;
                default -> NONE;
            };
        }

        public boolean pairsWith(EmphasisIndicator nextEmphasis) {
            return switch (this) {
                case ITALIC, BOLD, BITALIC, UNDERLINED -> this == nextEmphasis;
                default -> false;
            };
        }

        public Emphasis getEmphasis() {
            return emphasis;
        }
    }

	@Override
	public String toString() {
		StringBuilder res = new StringBuilder();
		for (EmphasizedTextPart string : formattings) {
			res.append(string.getText());
		}
		return res.toString();
	}

	@Override
	public void convertToUpperCase() {
		for (EmphasizedTextPart string : this.formattings) {
			string.setText(string.getText().toUpperCase());
		}
	}

	@Override
	public String getRawText() {
		return rawText;
	}

}