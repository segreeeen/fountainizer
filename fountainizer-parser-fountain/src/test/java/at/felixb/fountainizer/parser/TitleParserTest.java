package at.felixb.fountainizer.parser;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.core.api.parser.Content;
import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.types.LineType;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TitleParserTest {

    private static Content parse(String text) {
        // A hanging parser was the original bug, so never wait forever.
        return assertTimeoutPreemptively(Duration.ofSeconds(5),
                () -> FountainParserFactory.create(new TestOptions()).parse(text).content());
    }

    private static List<String> title(Content c, LineType type) {
        return c.getTitlepageLines().getOrDefault(type, List.of()).stream().map(Line::getText).toList();
    }

    private static List<String> body(Content c) {
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < c.getLineCount(); i++) {
            Line l = c.get(i);
            lines.add(l.getLineType() + ":" + (l.getText() == null ? "" : l.getText()));
        }
        return lines;
    }

    @Test
    void everyLineHasAType() {
        // the empty line that ends the title page belongs neither to the title page nor to the body
        Content c = parse("Title: Big Fish\nAuthor: Me\n\nINT. HOUSE - DAY");
        for (Line l : c) {
            assertTrue(l.getLineType() != null, "line " + l.getLineNr() + " has no type");
        }
        Line separator = c.get(0).getPrev();
        assertEquals(LineType.EMPTY, separator.getLineType());
    }

    @Test
    void singleTitleLine() {
        Content c = parse("Title: Big Fish\n\nINT. HOUSE - DAY");
        assertEquals(List.of("Big Fish"), title(c, LineType.TITLEPAGE_TITLE));
        assertEquals(List.of("HEADING:INT. HOUSE - DAY"), body(c));
    }

    @Test
    void fullTitlePage() {
        Content c = parse("""
                Title: Big Fish
                Credit: Written by
                Author: John August
                Source: Based on the novel by Daniel Wallace
                Draft date: 1/20/2003
                Contact: john@example.com
                Notes: First draft
                Copyright: (c) 2003

                INT. HOUSE - DAY

                BOB
                Hi.""");

        assertEquals(List.of("Big Fish"), title(c, LineType.TITLEPAGE_TITLE));
        assertEquals(List.of("Written by", "John August", "Based on the novel by Daniel Wallace"),
                title(c, LineType.TITLEPAGE_CENTERED));
        assertEquals(List.of("john@example.com", "First draft", "(c) 2003"), title(c, LineType.TITLEPAGE_LEFT));
        assertEquals(List.of("1/20/2003"), title(c, LineType.TITLEPAGE_RIGHT)); // the draft at the bottom right
        assertEquals(LineType.HEADING, c.getFirst().getLineType());
        assertEquals("INT. HOUSE - DAY", c.getFirst().getText());
        assertEquals(4, c.getLineCount()); // heading, empty, BOB, Hi.
    }

    @Test
    void multiLineValues() {
        // In Fountain the continuation lines are indented; the parser sees them trimmed.
        Content c = parse("""
                Title:
                    _**BRICK & STEEL**_
                    _**FULL RETIRED**_
                Credit: Written by
                Author: Stu Maschwitz
                Contact:
                    Next Level Productions
                    1588 Mission Dr.
                    Solvang, CA 93463

                EXT. BRICK'S PATIO - DAY""");

        assertEquals(List.of("_**BRICK & STEEL**_", "_**FULL RETIRED**_"), title(c, LineType.TITLEPAGE_TITLE));
        assertEquals(List.of("Written by", "Stu Maschwitz"), title(c, LineType.TITLEPAGE_CENTERED));
        assertEquals(List.of("Next Level Productions", "1588 Mission Dr.", "Solvang, CA 93463"),
                title(c, LineType.TITLEPAGE_LEFT));
        assertEquals("EXT. BRICK'S PATIO - DAY", c.getFirst().getText());
    }

    @Test
    void keysAreCaseInsensitiveAndAuthorsIsSupported() {
        Content c = parse("TITLE: Big Fish\nAUTHORS: A and B\ndraft DATE: today\n\nINT. HOUSE - DAY");
        assertEquals(List.of("Big Fish"), title(c, LineType.TITLEPAGE_TITLE));
        assertEquals(List.of("A and B"), title(c, LineType.TITLEPAGE_CENTERED));
        assertEquals(List.of("today"), title(c, LineType.TITLEPAGE_RIGHT));
    }

    @Test
    void unknownKeysAreNotPrintedButStillBelongToTheTitlePage() {
        Content c = parse("Title: Big Fish\nRevision: Blue\nFoo: bar\n  baz\n\nINT. HOUSE - DAY");
        assertEquals(List.of("Big Fish"), title(c, LineType.TITLEPAGE_TITLE));
        assertTrue(title(c, LineType.TITLEPAGE_LEFT).isEmpty());
        assertTrue(title(c, LineType.TITLEPAGE_CENTERED).isEmpty());
        assertEquals(List.of("HEADING:INT. HOUSE - DAY"), body(c));
    }

    @Test
    void optionsOfTheEditorAreATitlePageOfTheirOwnAndNotPrinted() {
        Content c = parse("Fountainizer: no character page\n\nINT. HOUSE - DAY");
        assertTrue(c.getTitlepageLines().isEmpty());
        assertEquals(List.of("HEADING:INT. HOUSE - DAY"), body(c));

        c = parse("Title: Big Fish\nFountainizer: no take numbers\n\nINT. HOUSE - DAY");
        assertEquals(List.of("Big Fish"), title(c, LineType.TITLEPAGE_TITLE));
        assertTrue(title(c, LineType.TITLEPAGE_LEFT).isEmpty());
        assertTrue(title(c, LineType.TITLEPAGE_CENTERED).isEmpty());
    }

    @Test
    void noTitlePage() {
        Content c = parse("INT. HOUSE - DAY\n\nBOB\nHi.");
        assertTrue(c.getTitlepageLines().isEmpty());
        assertEquals("INT. HOUSE - DAY", c.getFirst().getText());
        assertEquals(4, c.getLineCount());
    }

    @Test
    void firstLineWithUnknownKeyIsNoTitlePage() {
        Content c = parse("Note to self: fix act two\n\nINT. HOUSE - DAY");
        assertTrue(c.getTitlepageLines().isEmpty());
        assertEquals(3, c.getLineCount());
    }

    @Test
    void scriptConsistingOnlyOfATitlePage() {
        Content c = parse("Title: Big Fish\nAuthor: John August");
        assertEquals(List.of("Big Fish"), title(c, LineType.TITLEPAGE_TITLE));
        assertEquals(List.of("John August"), title(c, LineType.TITLEPAGE_CENTERED));
        assertEquals(0, c.getLineCount());
    }

    @Test
    void theLinesOfOneKeyShareTheirNumberCountedPerPlace() {
        Content c = parse("""
                Title: Big Fish
                Credit: Written by
                Author: John August
                Contact:
                    John August
                    john@example.com
                Notes: First draft

                INT. HOUSE - DAY""");
        assertEquals(List.of(1, 2), numbers(c, LineType.TITLEPAGE_CENTERED));
        assertEquals(List.of(1, 1, 2), numbers(c, LineType.TITLEPAGE_LEFT)); // the two lines of the contact: one entry
        assertEquals(List.of(1), numbers(c, LineType.TITLEPAGE_TITLE));
    }

    private static List<Integer> numbers(Content c, LineType type) {
        return c.getTitlepageLines().get(type).stream().map(Line::getLineTypeNumber).toList();
    }

    @Test
    void eachPlaceHasAFixedOrderWhateverTheOrderOfTheScript() {
        Content c = parse("Source: nach einer Novelle\nAuthor: Anna\nContact: anna@example.org\n"
                + "Credit: geschrieben von\nDraft date: 1.1.2027\nTitle: Die Tür\nNotes: Entwurf\n\nINT. KÜCHE\n");
        assertEquals(List.of("Die Tür"), title(c, LineType.TITLEPAGE_TITLE));
        assertEquals(List.of("geschrieben von", "Anna", "nach einer Novelle"), title(c, LineType.TITLEPAGE_CENTERED));
        assertEquals(List.of("anna@example.org", "Entwurf"), title(c, LineType.TITLEPAGE_LEFT));
        assertEquals(List.of("1.1.2027"), title(c, LineType.TITLEPAGE_RIGHT));
    }

    @Test
    void theLinesOfAKeyStayTogetherAndTheSameKeyKeepsTheOrderOfTheScript() {
        Content c = parse("Title: Die Tür\nAuthor: Anna\nSource: Novelle\nAuthor: Bert\nCarla\n"
                + "Credit: von\n\nINT. KÜCHE\n");
        assertEquals(List.of("von", "Anna", "Bert", "Carla", "Novelle"), title(c, LineType.TITLEPAGE_CENTERED));
        // the numbers keep the entries apart: Bert and Carla are one, Anna another
        List<Integer> numbers = c.getTitlepageLines().get(LineType.TITLEPAGE_CENTERED).stream()
                .map(Line::getLineTypeNumber).toList();
        assertEquals(numbers.get(2), numbers.get(3));
        assertNotEquals(numbers.get(1), numbers.get(2));
    }

    @Test
    void everyKeyWithAValueIsThereByItsKeyPrintedOrNot() {
        Content c = parse("""
                Title: The Big
                    Night
                Authors:
                    Ann
                    Bob
                Draft   Date: 1.2.2026
                Revision: Blue
                Contact:

                INT. HOUSE - DAY
                """);
        java.util.Map<String, List<Line>> fields = c.getTitlePageFields();
        assertEquals(List.of("title", "author", "draft date", "revision"), List.copyOf(fields.keySet()),
                "a key without a value is not there");
        assertEquals(List.of("The Big", "Night"), fields.get("title").stream().map(Line::getText).toList());
        assertEquals(List.of("Ann", "Bob"), fields.get("author").stream().map(Line::getText).toList());
        assertEquals(List.of("Blue"), fields.get("revision").stream().map(Line::getText).toList());
        assertTrue(parse("INT. HOUSE - DAY\n").getTitlePageFields().isEmpty());
    }

    @Test
    void anotherNameOfAKeyIsKeptAsThatKey() {
        assertEquals("author", TitleParser.key("Authors"));
        assertEquals("draft date", TitleParser.key("  Date "));
        assertEquals("draft date", TitleParser.key("Draft   Date"));
        assertEquals("narrator", TitleParser.key("Narrator"), "a key of its own stays as it is");

        Content c = parse("Title: Night\nDate: 1.2.2026\n\nINT. HOUSE - DAY\n");
        assertEquals(List.of("1.2.2026"),
                c.getTitlePageFields().get("draft date").stream().map(Line::getText).toList());
    }
}
