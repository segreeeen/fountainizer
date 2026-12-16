package at.felixb.fountainizer.parser;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.parser.extension.ParserExtension;
import at.felixb.fountainizer.core.api.parser.extension.TitlePageField.Place;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.parser.extension.ParserExtensionBuilder;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Keys of the title page an extension adds, with a radio play. */
class CustomTitlePageFieldTest {

    private static final ParserExtension RADIO = ParserExtensionBuilder.extension("radio")
            .titlePageField("Narrator", Place.LEFT)
            .titlePageField("Studio", Place.HIDDEN)
            .build();

    private static ParserResult parse(String text, ParserExtension... extensions) {
        return FountainParserFactory.create(new TestOptions(), List.of(extensions)).parse(text);
    }

    private static List<String> texts(List<Line> lines) {
        return lines == null ? List.of() : lines.stream().map(Line::getText).toList();
    }

    @Test
    void aKeyIsPrintedAtItsPlaceAndKeptByItself() {
        ParserResult r = parse("Title: The Door\nContact: Felix\nNarrator: Anna\nBert\nStudio: 3\n\nAnna waits.",
                RADIO);
        List<Line> left = r.content().getTitlepageLines().get(LineType.TITLEPAGE_LEFT);
        assertEquals(List.of("Felix", "Anna", "Bert"), texts(left)); // with the built-in contact, continued
        assertEquals(List.of(1, 2, 2), left.stream().map(Line::getLineTypeNumber).toList()); // the second entry
        assertEquals(List.of("Anna", "Bert"), texts(r.content().getCustomTitlePageFields().get("Narrator")));

        // not printed: not among the printed lines, but kept by its key
        assertEquals(List.of("3"), texts(r.content().getCustomTitlePageFields().get("Studio")));
        assertEquals(LineType.TITLEPAGE, r.content().getCustomTitlePageFields().get("Studio").getFirst().getLineType());
        assertTrue(r.content().getTitlepageLines().values().stream().flatMap(List::stream)
                .noneMatch(line -> line.getText().equals("3")));
        assertEquals("Anna waits.", r.content().get(0).getText()); // the body starts after the title page
        assertEquals(LineType.ACTION, r.content().get(0).getLineType());
    }

    @Test
    void theTitlePageMayStartWithAKeyOfAnExtension() {
        String text = "Narrator: Anna\n\nAnna waits.";
        ParserResult r = parse(text, RADIO);
        assertEquals(List.of("Anna"), texts(r.content().getTitlepageLines().get(LineType.TITLEPAGE_LEFT)));
        assertEquals("Anna waits.", r.content().get(0).getText()); // the body starts after it
        // without the extension, it is no title page, as before
        ParserResult plain = parse(text);
        assertEquals("Narrator: Anna", plain.content().get(0).getText());
        assertEquals(LineType.ACTION, plain.content().get(0).getLineType());
        assertTrue(plain.content().getCustomTitlePageFields().isEmpty());
    }

    @Test
    void aBuiltInKeyWinsOverOneOfAnExtension() {
        ParserExtension notes = ParserExtensionBuilder.extension("radio").titlePageField("Notes", Place.HIDDEN).build();
        ParserResult r = parse("Title: The Door\nNotes: read slowly\n\nAnna waits.", notes);
        assertEquals(List.of("read slowly"), texts(r.content().getTitlepageLines().get(LineType.TITLEPAGE_LEFT)));
        assertTrue(r.content().getCustomTitlePageFields().isEmpty());
    }

    @Test
    void ofTwoExtensionsWithTheSameKeyTheFirstByIdWins() {
        ParserExtension right = ParserExtensionBuilder.extension("a-radio").titlePageField("NARRATOR", Place.RIGHT)
                .build();
        ParserResult r = parse("Title: The Door\nnarrator: Anna\n\nAnna waits.", RADIO, right);
        assertEquals(List.of("Anna"), texts(r.content().getTitlepageLines().get(LineType.TITLEPAGE_RIGHT)));
        assertNull(r.content().getTitlepageLines().get(LineType.TITLEPAGE_LEFT));
        assertEquals(List.of("Anna"), texts(r.content().getCustomTitlePageFields().get("NARRATOR")));
    }

    @Test
    void keysOfExtensionsComeAfterTheBuiltInOnesInTheOrderTheExtensionsGiveThem() {
        ParserExtension cast = ParserExtensionBuilder.extension("cast")
                .titlePageField("Speaker", Place.LEFT)
                .titlePageField("Music", Place.LEFT)
                .build();
        ParserResult r = parse("Title: The Door\nMusic: Carla\nNarrator: Anna\nSpeaker: Bert\nContact: Felix\n\n"
                + "Anna waits.", RADIO, cast);
        // the extension "cast" before "radio" by id; within "cast" the speaker before the music
        assertEquals(List.of("Felix", "Bert", "Carla", "Anna"),
                texts(r.content().getTitlepageLines().get(LineType.TITLEPAGE_LEFT)));
    }
}
