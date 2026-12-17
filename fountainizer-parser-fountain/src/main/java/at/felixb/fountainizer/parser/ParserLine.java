package at.felixb.fountainizer.parser;

import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.StylizedTextPart;
import at.felixb.fountainizer.core.api.parser.extension.CustomLineType;
import at.felixb.fountainizer.core.api.parser.extension.InlineMarkup;
import at.felixb.fountainizer.core.api.types.HeadingType;
import at.felixb.fountainizer.core.api.types.LineType;

import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

public class ParserLine implements Line {
	private int lineNr;
    private int lineTypeNumber;

    private boolean dualDialogue;

    private String text = "";

    private LineType type;
	private HeadingType headingType;
    /** For a line of {@link LineType#CUSTOM}: its type; else null. */
    private CustomLineType customType;
    /** The number of a scene heading as written in the script, without the #; null for none. */
    private String sceneNumber;
    private int sectionLevel;
    /** The number the dialect gave the line; null for none. */
    private String number;
    /** The markup of the parser's extensions, in the order it is tried. */
    private List<InlineMarkup> inlineMarkups = List.of();
    /** For a line of a type of an extension: its text as it was written, before the type formatted it; else null. */
    private String textAsWritten;
	private Function<ParserLine, ParserLine> getPreviousLineFunction;
    private Function<ParserLine, ParserLine> getNextLineFunction;

	ParserLine(String text) {
		this.text = text;
		this.dualDialogue = false;
	}

	public void setLineNr(int lineNr) {
		this.lineNr = lineNr;
	}

	public boolean isDualDialogue() {
		return this.dualDialogue;
	}

	public int getLineTypeNumber() {
		return this.lineTypeNumber;
	}

	public String getText() {
		return this.text;
	}

	public LineType getLineType() {
		return this.type;
	}

	public HeadingType getHeadingType() {
		return this.headingType;
	}

	void setHeadingType(HeadingType headingType) {
		this.headingType = headingType;
	}

	public int getLineNr() {
		return this.lineNr;
	}

	public boolean emptyText() {
		return (this.text == null || this.text.isEmpty());
	}

	public ParserLine getPrev() {
		return this.getPreviousLineFunction.apply(this);
	}

	public ParserLine getNext() {
		return this.getNextLineFunction.apply(this);
	}

	public boolean hasNext() {
		return (getNext() != null);
	}

	public boolean hasPrev() {
		return (getPrev() != null);
	}

	public EmphasizedText getRichString() {
		String text = getText() == null ? "" : getText(); // a line without text, such as an empty one, has empty text
		EmphasizedText rich = inlineMarkups.isEmpty()
				? new EmphasizedText(text, null)
				: EmphasizedText.withMarkups(text, inlineMarkups);
		if (customType != null) {
			// the emphasis of the type goes on the whole line, on top of what is written in it
			rich.emphasizeAll(customType.bold(), customType.italic(), customType.underlined());
		}
		return rich;
	}

	@Override
	public String getPlainText() {
		return getRichString().getStylizedTextParts().stream().filter(part -> !part.isComment())
				.map(StylizedTextPart::getText).collect(Collectors.joining());
	}

	@Override
	public Optional<CustomLineType> getCustomType() {
		return Optional.ofNullable(customType);
	}

	@Override
	public Optional<String> getSceneNumber() {
		return Optional.ofNullable(sceneNumber);
	}

	@Override
	public int getSectionLevel() {
		return sectionLevel;
	}

	void setSectionLevel(int sectionLevel) {
		this.sectionLevel = sectionLevel;
	}

	@Override
	public Optional<String> getNumber() {
		return Optional.ofNullable(number);
	}

	void setNumber(String number) {
		this.number = number;
	}

	void setSceneNumber(String sceneNumber) {
		this.sceneNumber = sceneNumber;
	}

	void setCustomType(CustomLineType customType) {
		this.customType = customType;
	}

	String getTextAsWritten() {
		return textAsWritten;
	}

	void setTextAsWritten(String textAsWritten) {
		this.textAsWritten = textAsWritten;
	}

	void setInlineMarkups(List<InlineMarkup> inlineMarkups) {
		this.inlineMarkups = inlineMarkups;
	}

	void setType(LineType type) {
		this.type = type;
	}

	void setText(String text) {
		this.text = text;
	}

	void setLineTypeNumber(int takeNumber) {
		this.lineTypeNumber = takeNumber;
	}

	void setDualDialogue(boolean dualDialogue) {
		this.dualDialogue = dualDialogue;
	}

	void setLineType(LineType type) {
		this.type = type;
	}

    /** True if the previous line is empty, or if there is none (the start of the script counts as empty). */
    boolean hasEmptyLineBefore() {
        ParserLine prev = prevSkippingComments();
        return prev == null || prev.emptyText();
    }

    /** True if the next line is empty, or if there is none (the end of the script counts as empty). */
    boolean hasEmptyLineAfter() {
        ParserLine next = nextSkippingComments();
        return next == null || next.emptyText();
    }

    /** Previous line, ignoring lines that only contained comments ({@link LineType#COMMENT}). */
    ParserLine prevSkippingComments() {
        ParserLine prev = getPrev();
        while (prev != null && prev.getLineType() == LineType.COMMENT) {
            prev = prev.getPrev();
        }
        return prev;
    }

    /** Next line, ignoring lines that only contained comments ({@link LineType#COMMENT}). */
    ParserLine nextSkippingComments() {
        ParserLine next = getNext();
        while (next != null && next.getLineType() == LineType.COMMENT) {
            next = next.getNext();
        }
        return next;
    }

	public void setGetPrevLineFunction(Function<ParserLine, ParserLine> getPreviousLineFunction) {
		this.getPreviousLineFunction = getPreviousLineFunction;
	}

	public void setGetNextLineFunction(Function<ParserLine, ParserLine> getNextLineFunction) {
		this.getNextLineFunction = getNextLineFunction;
	}
}
