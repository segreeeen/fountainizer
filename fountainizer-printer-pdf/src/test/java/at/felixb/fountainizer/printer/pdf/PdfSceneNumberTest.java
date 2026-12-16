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
        return print(script, java.util.Set.of());
    }

    private static List<Run> print(String script, java.util.Set<at.felixb.fountainizer.core.api.types.LineType> numbered)
            throws IOException {
        return print(script, numbered, TestPageLayout.of(TestPageLayout.Template.HOLLYWOOD, PageLayout.Paper.LETTER));
    }

    private static List<Run> print(String script, java.util.Set<at.felixb.fountainizer.core.api.types.LineType> numbered,
                                   PageLayout layout) throws IOException {
        TestOptions options = new TestOptions();
        options.setPrintCharacterPage(false);
        options.setNumbered(numbered);
        options.setPageLayout(layout);
        ParserResult parsed = FountainParserFactory.create(NumberingDialect.INSTANCE, List.of()).parse(script);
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
        // the mirror image of the left one: 24 pt after where the left margin of 1.5" would end on the right
        assertEquals(612 - 1.5F * INCH + 24, right.x(), 0.5, runs.toString());
        assertFalse(runs.stream().anyMatch(run -> run.text().contains("#")), runs.toString());
    }

    @Test
    void aHeadingWithoutANumberHasNone() throws IOException {
        List<Run> runs = print("INT. HOUSE - DAY\n\nJim sits.\n");
        assertEquals(List.of("INT. HOUSE - DAY", "Jim sits."),
                runs.stream().map(Run::text).filter(text -> !text.isEmpty() && !text.matches("\\d+\\.?")).toList());
    }

    @Test
    void numberedScenesAndActionGetTheirCountedNumbersInTheLeftMargin() throws IOException {
        List<Run> runs = print("INT. HOUSE - DAY\n\nJim sits.\n\nINT. GARDEN - DAY #7#\n\nAnn waits.\n",
                java.util.Set.of(at.felixb.fountainizer.core.api.types.LineType.HEADING,
                        at.felixb.fountainizer.core.api.types.LineType.ACTION));
        Run heading = run(runs, "INT. HOUSE - DAY", true);
        List<Run> onHeading = runs.stream().filter(r -> Math.abs(r.y() - heading.y()) < 0.5 && r.text().equals("1"))
                .toList();
        assertEquals(2, onHeading.size(), runs.toString()); // in both margins
        Run action = run(runs, "Ann waits.", true);
        Run actionNumber = run(runs, "2", true);
        assertEquals(action.y(), actionNumber.y(), 0.5);
        assertTrue(actionNumber.x() < action.x(), runs.toString());
        Run firstAction = run(runs, "Jim sits.", true);
        assertTrue(runs.stream().anyMatch(r -> r.text().equals("1") && Math.abs(r.y() - firstAction.y()) < 0.5),
                runs.toString());
        assertTrue(runs.stream().anyMatch(r -> r.text().equals("7")), runs.toString());
    }

    @Test
    void theNumbersStandWhereThePageLayoutSays() throws IOException {
        TestPageLayout layout = TestPageLayout.of(TestPageLayout.Template.HOLLYWOOD, PageLayout.Paper.LETTER)
                .withNumberPlace(at.felixb.fountainizer.core.api.types.LineType.ACTION,
                        new TestPageLayout.NumberPlace(PageLayout.NumberSide.RIGHT, 12))
                .withNumberPlace(at.felixb.fountainizer.core.api.types.LineType.CHARACTER,
                        new TestPageLayout.NumberPlace(PageLayout.NumberSide.LEFT, 30));
        List<Run> runs = print("Jim sits.\n\nJIM\nHello.\n",
                java.util.Set.of(at.felixb.fountainizer.core.api.types.LineType.ACTION,
                        at.felixb.fountainizer.core.api.types.LineType.CHARACTER), layout);
        Run action = run(runs, "Jim sits.", true);
        List<Run> actionNumbers = runs.stream().filter(r -> r.text().equals("1") && Math.abs(r.y() - action.y()) < 0.5)
                .toList();
        assertEquals(1, actionNumbers.size(), runs.toString());
        // mirrored: as far from the right edge of the paper as one 12 pt left of the column from the left edge
        assertEquals(612 - 1.5F * INCH + 12, actionNumbers.getFirst().x(), 0.5);
        Run character = run(runs, "JIM", true);
        Run take = runs.stream().filter(r -> Math.abs(r.y() - character.y()) < 0.5 && r.text().matches("\\d+"))
                .findFirst().orElseThrow(() -> new AssertionError(runs));
        assertTrue(take.x() < 1.5F * INCH - 30, runs.toString()); // left of the column, 30 pt away
        assertTrue(take.x() > 1.5F * INCH - 30 - 20, runs.toString());
    }
}
