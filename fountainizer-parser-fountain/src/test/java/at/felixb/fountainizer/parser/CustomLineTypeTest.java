package at.felixb.fountainizer.parser;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.parser.StylizedTextPart;
import at.felixb.fountainizer.core.api.parser.extension.CustomLineType;
import at.felixb.fountainizer.core.api.parser.extension.LineContext;
import at.felixb.fountainizer.core.api.parser.extension.LineRule;
import at.felixb.fountainizer.core.api.parser.extension.ParserExtension;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.parser.extension.CustomLineTypeBuilder;
import at.felixb.fountainizer.parser.extension.ParserExtensionBuilder;
import at.felixb.fountainizer.parser.extension.ParserExtensionException;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Types of lines an extension adds, with a radio play that marks sound effects with
 * {@code SOUND:}.
 */
class CustomLineTypeTest {

    private static final CustomLineType SOUND = CustomLineTypeBuilder.lineType("radio.sound", "Sound").uppercase()
            .build();

    /** A line that starts with {@code SOUND:} is a sound; the marker is 6 characters long. */
    private static final LineRule SOUNDS = line -> line.text().startsWith("SOUND:")
            ? Optional.of(line.match(SOUND, 6)) : Optional.empty();

    private static ParserExtension radio(LineRule.Place place) {
        return ParserExtensionBuilder.extension("radio").lineType(SOUND).lineRule(place, SOUNDS).build();
    }

    private static ParserResult parse(String text, ParserExtension... extensions) {
        return FountainParserFactory.create(new TestOptions(), List.of(extensions)).parse(text);
    }

    @Test
    void aLineOfTheTypeIsCustomWithoutItsMarker() {
        ParserResult r = parse("Anna opens the door.\n\nSOUND: a door creaks\n\nShe goes in.",
                radio(LineRule.Place.BEFORE_BUILTIN));
        Line sound = r.content().get(2);
        assertEquals(LineType.CUSTOM, sound.getLineType());
        assertEquals(Optional.of(SOUND), sound.getCustomType());
        assertEquals("A DOOR CREAKS", sound.getText()); // without the marker, in capitals
        assertEquals(Optional.empty(), r.content().get(0).getCustomType());
        assertEquals(Map.of("radio.sound", 1), r.metaData().getCustomCounts());
        assertEquals(2, r.metaData().getAction()); // a sound is not counted as action
    }

    @Test
    void withoutExtensionsTheLineIsWhatItWasBefore() {
        ParserResult r = parse("Anna opens the door.\n\nSOUND: a door creaks");
        assertEquals(LineType.ACTION, r.content().get(2).getLineType());
        assertEquals("SOUND: a door creaks", r.content().get(2).getText());
        assertTrue(r.metaData().getCustomCounts().isEmpty());
    }

    @Test
    void aRuleBeforeTheBuiltInTypesWinsOverThem() {
        // "SOUND: DOOR" alone between empty lines, followed by text, would be a character
        String text = "Anna waits.\n\nSOUND: DOOR\nIt creaks.";
        assertEquals(LineType.CHARACTER, parse(text).content().get(2).getLineType());
        assertEquals(LineType.CUSTOM, parse(text, radio(LineRule.Place.BEFORE_BUILTIN)).content().get(2).getLineType());
        // instead of action, the rule is not asked for a character
        assertEquals(LineType.CHARACTER,
                parse(text, radio(LineRule.Place.INSTEAD_OF_ACTION)).content().get(2).getLineType());
    }

    @Test
    void aRuleInsteadOfActionIsNotAskedForDialogue() {
        String text = "ANNA\nSOUND: is not a sound here\n\nSOUND: but here";
        ParserResult r = parse(text, radio(LineRule.Place.INSTEAD_OF_ACTION));
        assertEquals(LineType.DIALOGUE, r.content().get(1).getLineType());
        assertEquals(LineType.CUSTOM, r.content().get(3).getLineType());
    }

    @Test
    void aLineOfTheTypeEndsADialogueBlock() {
        ParserResult r = parse("ANNA\nHello.\nSOUND: a door\nWho is there?", radio(LineRule.Place.BEFORE_BUILTIN));
        assertEquals(LineType.DIALOGUE, r.content().get(1).getLineType());
        assertEquals(LineType.CUSTOM, r.content().get(2).getLineType());
        assertEquals(LineType.ACTION, r.content().get(3).getLineType()); // no more dialogue
    }

    @Test
    void theTypeSaysHowItsTextIsPrinted() {
        CustomLineType shout = CustomLineTypeBuilder.lineType("radio.shout", "Shout").bold().underlined().printMarker()
                .build();
        ParserExtension extension = ParserExtensionBuilder.extension("radio").lineType(shout)
                .lineRule(LineRule.Place.BEFORE_BUILTIN, line -> line.text().startsWith("!")
                        ? Optional.of(line.match(shout, 1)) : Optional.empty())
                .build();
        Line line = parse("Anna.\n\n!Help *now*", extension).content().get(2);
        assertEquals("!Help *now*", line.getText()); // the marker is printed, the text not in capitals
        List<? extends StylizedTextPart> parts = line.getRichString().getStylizedTextParts();
        assertTrue(parts.stream().allMatch(part -> part.isBold() && part.isUnderline()));
        assertTrue(parts.stream().anyMatch(part -> part.isItalic() && part.getText().equals("now"))); // kept
    }

    @Test
    void theRuleSeesTheLineAndItsNeighbours() {
        List<LineContext> seen = new ArrayList<>();
        ParserExtension watcher = ParserExtensionBuilder.extension("watch").lineRule(LineRule.Place.BEFORE_BUILTIN,
                line -> {
            seen.add(line);
            return Optional.empty();
        }).build();
        parse("ANNA\nHello.\n/* gone */\nBye.", watcher);
        LineContext hello = seen.get(1);
        assertEquals("Hello.", hello.text());
        assertEquals(Optional.of(LineType.CHARACTER), hello.previousType());
        assertEquals("ANNA", hello.previousText());
        assertEquals("Bye.", hello.nextText()); // the line of comments is skipped
        assertEquals(false, hello.emptyLineBefore());
        assertEquals(Optional.empty(), seen.get(0).previousType());
        assertTrue(seen.get(0).emptyLineBefore()); // the start counts as empty
    }

    @Test
    void theFirstExtensionByIdWins() {
        CustomLineType noise = CustomLineTypeBuilder.lineType("a-noise.noise", "Noise").build();
        ParserExtension first = ParserExtensionBuilder.extension("a-noise").lineType(noise)
                .lineRule(LineRule.Place.BEFORE_BUILTIN, line -> Optional.of(line.match(noise))).build();
        Line line = parse("SOUND: a door", radio(LineRule.Place.BEFORE_BUILTIN), first).content().get(0);
        assertEquals(Optional.of(noise), line.getCustomType());
        assertEquals("SOUND: a door", line.getText()); // no marker
    }

    @Test
    void aTypeTheExtensionDoesNotHaveDoesNotCount() {
        ParserExtension stranger = ParserExtensionBuilder.extension("stranger")
                .lineRule(LineRule.Place.BEFORE_BUILTIN, line -> Optional.of(line.match(SOUND))).build();
        assertEquals(LineType.ACTION, parse("Anna waits.", stranger).content().get(0).getLineType());
    }

    @Test
    void aFailingRuleTellsItsExtension() {
        ParserExtension broken = ParserExtensionBuilder.extension("broken").lineRule(LineRule.Place.BEFORE_BUILTIN,
                line -> {
            throw new IllegalStateException("oops");
        }).build();
        ParserExtensionException e = assertThrows(ParserExtensionException.class, () -> parse("Anna.", broken));
        assertEquals("broken", e.extensionId());

        ParserExtension tooLong = ParserExtensionBuilder.extension("radio").lineType(SOUND)
                .lineRule(LineRule.Place.BEFORE_BUILTIN, line -> Optional.of(line.match(SOUND, 99))).build();
        assertEquals("radio", assertThrows(ParserExtensionException.class, () -> parse("Anna.", tooLong))
                .extensionId());
    }
}
