package at.felixb.fountainizer.printer.pdf.pager;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.printer.pdf.PdfPrinter;
import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDTrueTypeFont;
import org.apache.pdfbox.pdmodel.font.encoding.Encoding;
import org.apache.pdfbox.pdmodel.font.encoding.WinAnsiEncoding;

public class PagerController {
	public static class PagerType {
		public static final Class<TitlePager> TITLE_PAGER = TitlePager.class;

		public static final Class<StandardPager> STANDARD_PAGER = StandardPager.class;
	}

	static final Color STANDARD_TEXT_COLOR = Color.BLACK;

	static final int STANDARD_FONT_SIZE = 12;

	static final float LINE_HEIGHT_FACTOR = 1.2F;

	static final float UNDER_LINE_FACTOR = 1.1F;

	static final float UNDER_LINE_CORRECTION = 3.0F;

	protected static final int FIRST = 1;

	protected static final int SECOND = 2;

	private final PDDocument doc;

	private final HashMap<Class<? extends AbstractPager<?>>, AbstractPager<?>> pagers;

	/** Every pager, in the order its pages go into the document: the order they were asked for. */
	private final List<AbstractPager<?>> printOrder = new ArrayList<>();

	final PDFont font;

	final PDFont boldFont;

	final PDFont italicFont;

	final PDFont boldItalicFont;

	final float marginTop;

	final float marginLeft;

	final float marginRight;

	final float marginBottom;

	final Options options;

	public PagerController(float marginLeft, float marginRight, float marginTop, float marginBottom, Options options) throws IOException {
		this.doc = new PDDocument();
		this.marginLeft = marginLeft;
		this.marginRight = marginRight;
		this.marginTop = marginTop;
		this.marginBottom = marginBottom;
		this.options = options;
		this.font = (PDFont)PDTrueTypeFont.load(this.doc, PdfPrinter.class.getResourceAsStream("/courier-prime/CourierPrime.ttf"), (Encoding)WinAnsiEncoding.INSTANCE);
		this.boldFont = (PDFont)PDTrueTypeFont.load(this.doc, PdfPrinter.class.getResourceAsStream("/courier-prime/CourierPrimeBold.ttf"), (Encoding)WinAnsiEncoding.INSTANCE);
		this.italicFont = (PDFont)PDTrueTypeFont.load(this.doc, PdfPrinter.class.getResourceAsStream("/courier-prime/CourierPrimeItalic.ttf"), (Encoding)WinAnsiEncoding.INSTANCE);
		this.boldItalicFont = (PDFont)PDTrueTypeFont.load(this.doc, PdfPrinter.class.getResourceAsStream("/courier-prime/CourierPrimeBoldItalic.ttf"), (Encoding)WinAnsiEncoding.INSTANCE);
		this.pagers = new HashMap<>();
	}

	public <T extends AbstractPager<?>> T getPager(Class<T> PAGER_TYPE) throws IOException {
		if (this.pagers.containsKey(PAGER_TYPE))
			return PAGER_TYPE.cast(this.pagers.get(PAGER_TYPE));
		AbstractPager<?> p = PagerFactory.getPager(PAGER_TYPE, this);
		this.pagers.put(PAGER_TYPE, p);
		this.printOrder.add(p);
		return PAGER_TYPE.cast(p);
	}

	/**
	 * A new pager for pages the caller of the printer adds. Unlike the others there can be several, one for each
	 * place in the print; its pages go into the document after those of the pagers asked for before it.
	 */
	public AddedPager addedPager() throws IOException {
		AddedPager pager = new AddedPager(this);
		this.printOrder.add(pager);
		return pager;
	}

    public byte[] createPDF() throws IOException {
        finalizeDocument();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        this.doc.save(out);
        this.doc.close();
        closePagers(); // every pager has its own document; like createPDF(String)
        return out.toByteArray();
    }

    public void createPDF(String fileName) throws IOException {
        finalizeDocument();
        this.doc.save(fileName);
        this.doc.close();
        closePagers();
    }

	/** Puts the pages of every pager into the document, in the order the pagers were asked for. */
	private void finalizeDocument() throws IOException {
		if (this.printOrder.isEmpty())
			throw new IllegalStateException("There are no pagers to be written.");
		for (AbstractPager<?> pager : this.printOrder) {
			pager.closeStream();
			for (PDPage p : pager.getPages())
				this.doc.addPage(p);
		}
	}

	private void closePagers() throws IOException {
		for (AbstractPager<?> p : this.printOrder)
			p.close();
	}
}
