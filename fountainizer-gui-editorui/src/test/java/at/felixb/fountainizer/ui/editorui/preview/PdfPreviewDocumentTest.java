package at.felixb.fountainizer.ui.editorui.preview;

import at.felixb.fountainizer.ui.editorui.preview.PdfPreviewDocument;
import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The PDF preview always has title page and character page, and renders single pages as images. */
class PdfPreviewDocumentTest {

    private static final String SCRIPT = """
            Title: Big Fish

            INT. HOUSE - DAY

            JIM
            Hello.
            """;

    @Test
    void titlePageCharacterPageAndScript() throws Exception {
        try (PdfPreviewDocument pdf = PdfPreviewDocument.of(SCRIPT)) {
            assertEquals(3, pdf.pageCount());
        }
    }

    @Test
    void withoutTitlePageAndCharacters() throws Exception {
        try (PdfPreviewDocument pdf = PdfPreviewDocument.of("Just some action.")) {
            assertEquals(1, pdf.pageCount());
        }
    }

    @Test
    void rendersAPortraitPage() throws Exception {
        try (PdfPreviewDocument pdf = PdfPreviewDocument.of(SCRIPT)) {
            BufferedImage page = pdf.renderPage(0, 72);
            assertTrue(page.getWidth() > 500 && page.getHeight() > page.getWidth(),
                    () -> page.getWidth() + " x " + page.getHeight());
        }
    }
}
