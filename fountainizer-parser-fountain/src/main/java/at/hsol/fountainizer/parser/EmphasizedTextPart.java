package at.hsol.fountainizer.parser;

import at.hsol.fountainizer.core.api.parser.StylizedTextPart;

import java.util.List;

/**
 * @author Lukas Theis
 */
class EmphasizedTextPart implements StylizedTextPart {

	private boolean underline = false;
	private boolean bold = false;
	private boolean italic = false;
	private String text = "";
    private boolean comment;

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

    private void setComment(boolean comment) {
        this.comment = true;
    }

    EmphasizedTextPart cloneWithNewText(String text) {
		EmphasizedTextPart clone = new EmphasizedTextPart(underline, bold, italic);
		clone.setText(text);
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