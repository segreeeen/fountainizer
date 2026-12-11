package at.hsol.fountainizer.parser;

import at.hsol.fountainizer.core.api.parser.StylizedTextPart;
import at.hsol.fountainizer.core.api.parser.extension.InlineMarkup;

import java.util.List;
import java.util.Optional;

/**
 * @author Lukas Theis
 */
class EmphasizedTextPart implements StylizedTextPart {

	private boolean underline = false;
	private boolean bold = false;
	private boolean italic = false;
	private String text = "";
    private boolean comment;
    /** For text in markup of an extension: the id of that markup; else null. */
    private String markupId;

    EmphasizedTextPart(boolean underline, boolean bold, boolean italic) {
		setUnderline(underline);
		setBold(bold);
		setItalic(italic);
	}

	EmphasizedTextPart(String text, List<EmphasizedText.Emphasis> emphases) {
		this.text = text;
		emphases.forEach(s -> {
			switch (s) {
				case ITALIC -> setItalic(true);
				case BOLD -> setBold(true);
				case BITALIC -> {
					setBold(true);
					setItalic(true);
				}
				case UNDERLINED -> setUnderline(true);
			}
		});
	}

    /** This text is in {@code markup} of an extension: it gets its id and its style (plugin spec, 13.4). */
    void applyMarkup(InlineMarkup markup) {
        this.markupId = markup.id();
        switch (markup.style()) {
            case BOLD -> setBold(true);
            case ITALIC -> setItalic(true);
            case UNDERLINED -> setUnderline(true);
            case UPPERCASE -> setText(getText().toUpperCase());
            case HIDDEN -> {
                // never applied: hidden text is not a part at all (EmphasizedText#parse)
            }
        }
    }

    @Override
    public Optional<String> getMarkupId() {
        return Optional.ofNullable(markupId);
    }

    private void setComment(boolean comment) {
        this.comment = true;
    }

    EmphasizedTextPart cloneWithNewText(String text) {
		EmphasizedTextPart clone = new EmphasizedTextPart(underline, bold, italic);
		clone.setText(text);
		clone.markupId = markupId; // a line cut for printing keeps what markup its parts are
		return clone;

	}
	void setUnderline(boolean underline) {
		this.underline = underline;
	}

	@Override
	public boolean isUnderline() {
		return underline;
	}
	@Override
	public boolean isBold() {
		return bold;
	}

	@Override
	public boolean isItalic() {
		return italic;
	}

	@Override
	public String getText() {
		return text;
	}

    @Override
    public boolean isComment() {
        return comment;
    }

    @Override
	public String toString() {
		return text + ", Bold = " + bold + ", Italic = " + italic + ", Underlined = " + underline + "\n";
	}

	void setBold(boolean bold) {
		this.bold = bold;
	}

	void setItalic(boolean italic) {
		this.italic = italic;
	}

	void setText(String text) {
		this.text = text;
	}
}