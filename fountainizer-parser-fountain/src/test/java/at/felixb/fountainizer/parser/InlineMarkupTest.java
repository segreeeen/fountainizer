package at.felixb.fountainizer.parser;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.parser.StylizedTextPart;
import at.felixb.fountainizer.core.api.parser.extension.InlineMarkup.Style;
import at.felixb.fountainizer.core.api.parser.extension.ParserExtension;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.parser.extension.ParserExtensionBuilder;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Markup inside lines an extension adds, with a radio play. */
class InlineMarkupTest {

    /** {@code {{…}}}: directions for the speakers, printed bold; {@code <<…>>}: notes, not printed. */
    private static final ParserExtension RADIO = ParserExtensionBuilder.extension("radio")
            .inlineMarkup("radio.direction", "{{", "}}", Style.BOLD)
            .inlineMarkup("radio.note", "<<", ">>", Style.HIDDEN)
            .build();

    private static List<? extends StylizedTextPart> partsOf(String line, ParserExtension... extensions) {
        return parse(line, extensions).content().get(0).getRichString().getStylizedTextParts();
    }

    private static ParserResult parse(String text, ParserExtension... extensions) {
        return FountainParserFactory.create(new TestOptions(), List.of(extensions)).parse(text);
    }

    /** Each part as its text, with b, i, u for its emphasis and its markup after a colon. */
    private static List<String> described(List<? extends StylizedTextPart> parts) {
        return parts.stream().map(part -> part.getText() + "|" + (part.isBold() ? "b" : "")
                + (part.isItalic() ? "i" : "") + (part.isUnderline() ? "u" : "")
                + part.getMarkupId().map(id -> ":" + id).orElse("")).toList();
    }

    @Test
    void theTextOfMarkupIsAPartInItsStyleWithoutTheMarks() {
        assertEquals(List.of("Anna |", "slowly|b:radio.direction", " goes.|"),
                described(partsOf("Anna {{slowly}} goes.", RADIO)));
    }

    @Test
    void withoutTheExtensionTheMarksAreText() {
        assertEquals(List.of("Anna {{slowly}} goes.|"), described(partsOf("Anna {{slowly}} goes.")));
    }

    @Test
    void emphasisMayBeAroundMarkupAndInsideIt() {
        // after a closing * comes an empty part, as after "*x*" without extensions
        assertEquals(List.of("x|bi:radio.direction", "|"), described(partsOf("*{{x}}*", RADIO)));
        assertEquals(List.of("x|bi:radio.direction", "|"), described(partsOf("{{*x*}}", RADIO)));
        assertEquals(List.of("a |i", "b|bi:radio.direction", " c|i", "|"),
                described(partsOf("*a {{b}} c*", RADIO)));
    }

    @Test
    void anOpeningMarkWithoutAClosingOneIsText() {
        assertEquals(List.of("Anna {{goes.|"), described(partsOf("Anna {{goes.", RADIO)));
    }

    @Test
    void hiddenMarkupIsNoPartAndNotPrinted() {
        Line line = parse("Anna goes.<<too fast?>>", RADIO).content().get(0);
        assertEquals(List.of("Anna goes.|"), described(line.getRichString().getStylizedTextParts()));
        assertEquals("Anna goes.", line.getRichString().toString()); // what the PDF printer wraps
        assertEquals("Anna goes.<<too fast?>>", line.getText()); // the raw text keeps it, as it keeps *
        // a line of only hidden text still has a part
        assertEquals(List.of("|"), described(partsOf("<<only a note>>", RADIO)));
    }

    @Test
    void markupInCapitals() {
        ParserExtension loud = ParserExtensionBuilder.extension("radio").inlineMarkup("radio.loud", "!!", "!!",
                Style.UPPERCASE)
                .build();
        assertEquals(List.of("Anna |", "SHOUTS|:radio.loud"), described(partsOf("Anna !!shouts!!", loud)));
    }

    @Test
    void markupWorksOnTheTitlePageToo() {
        ParserResult r = parse("Title: The {{Door}}\n\nAnna waits.", RADIO);
        Line title = r.content().getTitlepageLines().get(LineType.TITLEPAGE_TITLE).getFirst();
        assertEquals(List.of("The |", "Door|b:radio.direction"),
                described(title.getRichString().getStylizedTextParts()));
    }

    @Test
    void whereTwoCouldStartTheFirstExtensionByIdWins() {
        ParserExtension other = ParserExtensionBuilder.extension("a-other")
                .inlineMarkup("a-other.mark", "{{", "}}", Style.ITALIC).build();
        assertEquals(List.of("x|i:a-other.mark"), described(partsOf("{{x}}", RADIO, other)));
    }

    @Test
    void aCutLineKeepsItsMarkup() {
        List<? extends StylizedTextPart> cut = parse("Anna {{slowly}} goes.", RADIO).content().get(0)
                .getRichString().substring(5, 9).getStylizedTextParts();
        StylizedTextPart slow = cut.stream().filter(part -> part.getText().equals("slow")).findFirst().orElseThrow();
        assertEquals(Optional.of("radio.direction"), slow.getMarkupId());
        assertTrue(slow.isBold());
    }

    @Test
    void everyLineHasItsPartsAlsoWithoutText() {
        // also an empty line has its parts, with and without extensions, and they are the same
        ParserResult with = parse("Anna geht.\n\nINT. HAUS - TAG\n", RADIO);
        ParserResult without = parse("Anna geht.\n\nINT. HAUS - TAG\n");
        java.util.Iterator<Line> lines = without.content().iterator();
        for (Line line : with.content()) {
            Line plain = lines.next();
            assertEquals(described(plain.getRichString().getStylizedTextParts()),
                    described(line.getRichString().getStylizedTextParts()), "line " + line.getLineNr());
        }
    }
}
