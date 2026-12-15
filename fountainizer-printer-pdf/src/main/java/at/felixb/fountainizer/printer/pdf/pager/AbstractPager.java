package at.felixb.fountainizer.printer.pdf.pager;

import at.felixb.fountainizer.core.api.types.PageLayout;
import at.felixb.fountainizer.core.api.types.Rgb;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.PDPageTree;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;

import java.awt.*;
import java.io.IOException;

public abstract class AbstractPager<T> implements Pager {

	protected Class<? extends AbstractPager<?>> type;
	protected final PagerController controller;

	protected final PDDocument document;
	protected PDPage currentPage;
	protected PDPageContentStream stream;

	protected Integer fontSize;
	protected Color color;
	protected float yPos;
	protected float xPos;
	protected float curY;

	AbstractPager(PagerController controller) throws IOException {
		this.controller = controller;
		this.fontSize = null;
		this.document = new PDDocument();
		this.nextPage();
		this.xPos = getMarginLeft();
		this.yPos = getPageHeight() - getMarginTop();
		this.color = null;
	}

	PDDocument getDoc() {
		return this.document;
	}

	void nextPage() throws IOException {
		if (currentPage != null) {
			finishPage();
			stream.close();
		}

		PageLayout.Paper paper = controller.options.pageLayout().paper();
		this.currentPage = new PDPage(new PDRectangle(paper.width(), paper.height()));
		this.document.addPage(currentPage);
		this.stream = new PDPageContentStream(document, currentPage);
		this.yPos = getPageHeight() - getMarginTop();
	}

	void nextLine(Float marginTop) {
		if (marginTop != null) {
			this.xPos = getMarginLeft();
			this.yPos -= (getLineHeight() + marginTop - PagerController.UNDER_LINE_CORRECTION);
		} else {
			this.xPos = getMarginLeft();
			this.yPos -= (getLineHeight() - PagerController.UNDER_LINE_CORRECTION);
		}
	}

	void nextLine() {
		nextLine(null);
	}

	void closeStream() throws IOException {
		finishPage();
		stream.stroke();
		stream.close();
	}

	void close() throws IOException {
		this.document.close();
	}

	void finishLine(float marginBottom) {
		yPos -= marginBottom;
	}

	protected void printString(String s, float x, float y, PDFont font, int fontSize, Color color) throws IOException {
		stream.beginText();
		setTextOptions(x, y, font, fontSize, color);
		stream.showText(s);
		stream.endText();
		stream.stroke();
	}

	protected boolean yExceeded(float heightAddition) {
		return (yPos - getMarginBottom() - getLineHeight() - heightAddition) < 0;
	}

	protected boolean yExceeded() {
		return yExceeded(0);
	}

	protected boolean xExceeded(float stringWidth, float marginRight) {
		return (xPos + stringWidth + getMarginRight() + marginRight) >= getPageWidth();
	}

	protected boolean xExceeded(float stringWidth) {
		return xExceeded(stringWidth, 0);
	}

	protected float getUnderLineDifference() {
		return controller.font.getFontDescriptor().getFontBoundingBox().getHeight() / 1000 * getFontSize()
				* PagerController.UNDER_LINE_FACTOR - getLineHeight();
	}

	public abstract void printContent(T t) throws IOException;

	@Override
	public boolean equals(Object obj) {
		if (this == obj)
			return true;
		if (obj == null)
			return false;
		if (getClass() != obj.getClass())
			return false;
		AbstractPager<?> other = (AbstractPager<?>) obj;
		return type == other.type;
	}

	@Override
	public float getLineHeight() {
		return controller.font.getFontDescriptor().getFontBoundingBox().getHeight() / 1000
				* PagerController.STANDARD_FONT_SIZE * PagerController.LINE_HEIGHT_FACTOR;
	}

	public float getLineHeight(int fontSize) {
		return controller.font.getFontDescriptor().getFontBoundingBox().getHeight() / 1000 * fontSize
				* PagerController.LINE_HEIGHT_FACTOR;
	}

	public float getPageCenter() {
		return getPageWidth() / 2;
	}

	@Override
	public float getPageWidth() {
		return currentPage.getMediaBox().getWidth() - getMarginLeft() - getMarginRight();
	}

	public float getAbsoluteWidth() {
		return currentPage.getMediaBox().getWidth();
	}

	@Override
	public float getPageHeight() {
		return currentPage.getMediaBox().getHeight();
	}

	public float getMarginTop() {
		return controller.marginTop;
	}

	public float getMarginLeft() {
		return controller.marginLeft;
	}

	public float getMarginRight() {
		return controller.marginRight;
	}

	public float getMarginBottom() {
		return controller.marginBottom;
	}

	@Override
	public PDFont getFont() {
		return controller.font;
	}

	@Override
	public PDFont getBoldFont() {
		return controller.boldFont;
	}

	@Override
	public PDFont getItalicFont() {
		return controller.italicFont;
	}

	@Override
	public PDFont getBoldItalicFont() {
		return controller.boldItalicFont;
	}

	@Override
	public int getFontSize() {
		if (fontSize != null) {
			return fontSize;
		} else {
			return PagerController.STANDARD_FONT_SIZE;
		}
	}

	public Color getColor() {
		if (color != null) {
			return color;
		} else {
			return PagerController.STANDARD_TEXT_COLOR;
		}
	}

	public void setColor(Color color) {
		this.color = color;
	}

	public void underline(float x, float y, float x2, float y2) throws IOException {
		stream.setLineWidth(0.1f);
		stream.moveTo(x, y);
		stream.lineTo(x2, y2);
		stream.stroke();
	}

	/** Prints what a finished page has besides its text; nothing unless a pager says so. */
	protected void finishPage() throws IOException {
	}

	protected void fillRectangle(float x, float y, float width, float height, Color fill) throws IOException {
		stream.setNonStrokingColor(fill);
		stream.addRect(x, y, width, height);
		stream.fill();
	}

	protected static Color color(Rgb rgb) {
		return new Color(rgb.red(), rgb.green(), rgb.blue());
	}

	/** The width of {@code text} in the regular font. */
	protected float textWidth(String text) throws IOException {
		return getFont().getStringWidth(text) / 1000 * getFontSize();
	}

	/** {@code text} with every character the font cannot print replaced by "?". */
	protected String printable(String text) {
		StringBuilder printable = new StringBuilder();
		text.codePoints().forEach(c -> {
			String character = Character.toString(c);
			try {
				getFont().encode(character);
				printable.append(character);
			} catch (IOException | IllegalArgumentException e) {
				printable.append('?');
			}
		});
		return printable.toString();
	}

	private void setTextOptions(float x, float y, PDFont font, int fontSize, Color color) throws IOException {
		stream.newLineAtOffset(x, y);
		stream.setNonStrokingColor(getColor());
		stream.setFont(font, fontSize);
	}

	PDPageTree getPages() {
		return document.getPages();
	}

}
