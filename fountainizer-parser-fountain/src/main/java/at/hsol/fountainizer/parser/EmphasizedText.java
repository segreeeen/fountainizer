package at.hsol.fountainizer.parser;

import at.hsol.fountainizer.core.api.parser.StylizedText;
import at.hsol.fountainizer.core.api.parser.StylizedTextPart;

import java.util.LinkedList;
import java.util.List;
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

	LinkedList<EmphasizedTextPart> parse(String rawText) {
		LinkedList<EmphasizedTextPart> formats = new LinkedList<>();

		char[] text = rawText.toCharArray();

		// the only rule we are going to follow is, that what has been activated last has to be deactivated first,
		// therefore we want a LIFO stack to push the starting format and if we detect a format again, we
		// compare if it is the one that should be closed.
		// if not -> exception,
		// if it is -> remove from stack
		Stack<EmphasisIndicator> emphasisQueue = new Stack<>();

		StringBuilder currentStyledTextBuilder = new StringBuilder();

		// going to use while so we can skip positions easier
		int pos = 0;
		while (pos < text.length) {
			char currentChar = text[pos];
			switch (currentChar) {
				case '_', '[', '*', '/' -> {
					EmphasisIndicator nextEmphasis = checkStyle(pos, text); // may be Italic, Bold or BoldItalic here
					boolean addStyle = false; //set this if style is not closing or no style is opened
					String currentStyledText = currentStyledTextBuilder.toString();
					if (!emphasisQueue.isEmpty()) {
                        EmphasisIndicator currentEmphasis = emphasisQueue.peek();
						if (currentEmphasis.pairsWith(nextEmphasis)) {
							pos += nextEmphasis.skip;
							if (!currentStyledText.isEmpty()) {
								formats.add(new EmphasizedTextPart(currentStyledText, new LinkedList<>(emphasisQueue.stream().map(EmphasisIndicator::getEmphasis).toList())));
							}
							currentStyledTextBuilder.setLength(0);
							emphasisQueue.pop();
						} else {
							addStyle = true;
						}
					} else {
						addStyle = true;
					}
					if (addStyle) {
						pos += nextEmphasis.skip;
						if (!currentStyledText.isEmpty()) {
							formats.add(new EmphasizedTextPart(currentStyledText, new LinkedList<>(emphasisQueue.stream().map(EmphasisIndicator::getEmphasis).toList())));
						}
						currentStyledTextBuilder.setLength(0);
						emphasisQueue.push(nextEmphasis);
					}
				}
				default -> currentStyledTextBuilder.append(currentChar);
			}

			pos++;
		}

		formats.add(new EmphasizedTextPart(currentStyledTextBuilder.toString(), new LinkedList<>(emphasisQueue.stream().map(EmphasisIndicator::getEmphasis).toList())));

		return formats;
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