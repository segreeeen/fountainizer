package at.felixb.fountainizer.printer.pdf.pager;

import at.felixb.fountainizer.core.api.parser.StylizedText;
import at.felixb.fountainizer.core.api.parser.StylizedTextPart;
import org.apache.pdfbox.pdmodel.font.PDFont;

import java.io.IOException;

public class PagerUtils {
    public static float stringWidth(AbstractPager<?> page, StylizedText fountainEmphasizedText) throws IOException {
        float width = 0.0f;
        for (StylizedTextPart richFormat : fountainEmphasizedText.getStylizedTextParts()) {
            PDFont font = selectFont(page, richFormat);
            float stringWidth = font.getStringWidth(richFormat.getText()) / 1000 * page.getFontSize();
            width = width + stringWidth;
        }
        return width;
    }

    public static float formatWidth(AbstractPager<?> page, StylizedTextPart richFormat) throws IOException {
            return selectFont(page, richFormat).getStringWidth(richFormat.getText()) / 1000 * page.getFontSize();
    }

    public static PDFont selectFont(Pager page, StylizedTextPart richFormat) {
        return selectFont(page, richFormat, false);
    }

    /**
     * The font of a part of a line; in a line set in italics as a whole ({@code italicLine}, such as lyrics) every
     * part is italic, and a bold part bold italic.
     */
    public static PDFont selectFont(Pager page, StylizedTextPart richFormat, boolean italicLine) {
        boolean italic = italicLine || richFormat.isItalic();
        if (richFormat.isBold() && italic) {
            return page.getBoldItalicFont();
        } else if (richFormat.isBold()) {
            return page.getBoldFont();
        } else if (italic) {
            return page.getItalicFont();
        } else {
            return page.getFont();
        }
    }
}
