package at.felixb.fountainizer.printer.pdf;

import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.types.PageLayout;
import at.felixb.fountainizer.parser.FountainParserFactory;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The number of a scene stands in both margins beside its heading; the heading is printed without it. */
class PdfSceneNumberTest {

    private static final float INCH = 72;

    /** A piece of text on the first page and where it begins. */
    private record Run(String text, float x, float y) {
    }

    private static List<Run> print(String script) throws IOException {
        PdfOptions options = new PdfOptions();
        options.setPrintCharacterPage(false);
        options.setPrintTakeNumbers(false);
        options.setPageLayout(PageLayout.of(PageLayout.Template.HOLLYWOOD, PageLayout.Paper.LETTER));
        ParserResult parsed = FountainParserFactory.create(options).parse(script);
        try (PDDocument pdf = PDDocument.load(PdfPrinterFactory.createByteArrayPrinter(options).printToBytes(parsed))) {
            List<Run> runs = new ArrayList<>();
            PDFTextStripper stripper = new PDFTextStripper() {
                @Override
                protected void writeString(String text, List<TextPosition> positions) {
                    // a line of the stripper may hold several runs: one per piece of text, split at large gaps
                    StringBuilder piece = new StringBuilder();
                    TextPosition start = null;
                    TextPosition previous = null;
                    for (TextPosition position : positions) {
                        if (previous != null && Math.abs(position.getXDirAdj() - previous.getXDirAdj()) > INCH / 2) {
                            runs.add(new Run(piece.toString().strip(), start.getXDirAdj(), start.getYDirAdj()));
                            piece.setLength(0);
                            start = null;
                        }
                        if (start == null) {
                            start = position;
                        }
                        piece.append(position.getUnicode());
                        previous = position;
                    }
                    if (start != null) {
                        runs.add(new Run(piece.toString().strip(), start.getXDirAdj(), start.getYDirAdj()));
                    }
                }
            };
            stripper.setEndPage(1);
            stripper.getText(pdf);
            return runs;
        }
    }

    private static Run run(List<Run> runs, String text, boolean left) {
        return runs.stream().filter(run -> run.text().equals(text))
                .reduce((a, b) -> left == (a.x() < b.x()) ? a : b).orElseThrow(() -> new AssertionError(runs));
    }

    @Test
    void theNumberStandsInBothMarginsOnTheLineOfTheHeading() throws IOException {
        List<Run> runs = print("INT. HOUSE - DAY #12A#\n\nJim sits.\n");
        Run heading = run(runs, "INT. HOUSE - DAY", true);
        Run left = run(runs, "12A", true);
        Run right = run(runs, "12A", false);
        assertEquals(heading.y(), left.y(), 0.5);
        assertEquals(heading.y(), right.y(), 0.5);
        assertTrue(left.x() < heading.x(), runs.toString());
        assertTrue(right.x() > 612 - INCH, runs.toString());
        assertFalse(runs.stream().anyMatch(run -> run.text().contains("#")), runs.toString());
    }

    @Test
    void aHeadingWithoutANumberHasNone() throws IOException {
        List<Run> runs = print("INT. HOUSE - DAY\n\nJim sits.\n");
        assertEquals(List.of("INT. HOUSE - DAY", "Jim sits."),
                runs.stream().map(Run::text).filter(text -> !text.isEmpty() && !text.matches("\\d+\\.?")).toList());
    }
}
