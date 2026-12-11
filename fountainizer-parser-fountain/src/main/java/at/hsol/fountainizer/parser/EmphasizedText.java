package at.hsol.fountainizer.parser;

import at.hsol.fountainizer.core.api.parser.StylizedText;
import at.hsol.fountainizer.core.api.parser.StylizedTextPart;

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
		char[] text = rawText.toCharArray();

		// 1) Find all potential markers.
		List<Marker> markers = new ArrayList<>();
		for (int pos = 0; pos < text.length; pos++) {
			if (text[pos] == '*' || text[pos] == '_') {
				Marker m = new Marker(pos, checkStyle(pos, text));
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

		int pos = 0;
		while (pos < text.length) {
			Marker m = paired.get(pos);
			if (m == null) {
				current.append(text[pos]);
				pos++;
				continue;
			}

			if (!current.isEmpty()) {
				formats.add(new EmphasizedTextPart(current.toString(), emphasesOf(active)));
				current.setLength(0);
			}
			if (!active.isEmpty() && active.peek().pairsWith(m.indicator)) {
				active.pop();
			} else {
				active.push(m.indicator);
			}
			pos += m.length();
		}

		formats.add(new EmphasizedTextPart(current.toString(), emphasesOf(active)));
		return formats;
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