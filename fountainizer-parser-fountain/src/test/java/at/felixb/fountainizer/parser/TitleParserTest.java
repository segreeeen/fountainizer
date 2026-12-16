package at.felixb.fountainizer.parser;

import at.felixb.fountainizer.core.api.parser.Content;
import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.types.LineType;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TitleParserTest {

    private static Content parse(String text) {
        // A hanging parser was the original bug, so never wait forever.
        return assertTimeoutPreemptively(Duration.ofSeconds(5),
                () -> FountainParserFactory.create().parse(text).content());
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
    void unknownKeysAreNotPrintedButStillBelongToTheTitlePage() {
        Content c = parse("Title: Big Fish\nRevision: Blue\nFoo: bar\n  baz\n\nINT. HOUSE - DAY");
        assertEquals(List.of("Big Fish"), title(c, LineType.TITLEPAGE_TITLE));
        assertTrue(title(c, LineType.TITLEPAGE_LEFT).isEmpty());
        assertTrue(title(c, LineType.TITLEPAGE_CENTERED).isEmpty());
        assertEquals(List.of("HEADING:INT. HOUSE - DAY"), body(c));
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

    private static List<Integer> numbers(Content c, LineType type) {
        return c.getTitlepageLines().get(type).stream().map(Line::getLineTypeNumber).toList();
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

    @Test
    void withoutADialectTheKeysArePlacedAsFountainRecommendsInTheOrderOfTheScript() {
        Content c = parse("""
                Title: Big Fish
                Source: a novel
                Credit: written by
                AUTHORS: John August
                Draft date: today
                Contact: john@example.com
                Notes: First draft
                Copyright: (c) 2003

                INT. HOUSE - DAY""");
        assertEquals(List.of("Big Fish"), title(c, LineType.TITLEPAGE_TITLE));
        assertEquals(List.of("a novel", "written by", "John August"), title(c, LineType.TITLEPAGE_CENTERED));
        assertEquals(List.of("today", "john@example.com"), title(c, LineType.TITLEPAGE_LEFT));
        assertEquals(List.of(), title(c, LineType.TITLEPAGE_RIGHT));
        assertEquals(List.of("HEADING:INT. HOUSE - DAY"), body(c));
    }
}
