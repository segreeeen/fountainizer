package at.felixb.fountainizer.ui.editorui.parser.dialect;

import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.parser.extension.ParserExtension;
import at.felixb.fountainizer.core.api.parser.extension.TitlePageField.Place;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.parser.FountainParserFactory;
import at.felixb.fountainizer.parser.extension.ParserExtensionBuilder;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A key the Fountainizer dialect places cannot be taken by an extension, with a radio play. */
class CustomTitlePageFieldTest {

    private static final ParserExtension RADIO = ParserExtensionBuilder.extension("radio")
            .titlePageField("Narrator", Place.LEFT)
            .titlePageField("Studio", Place.HIDDEN)
            .build();

    private static ParserResult parse(String text, ParserExtension... extensions) {
        return FountainParserFactory.create(FountainizerDialect.INSTANCE, List.of(extensions)).parse(text);
    }

    private static List<String> texts(List<Line> lines) {
        return lines == null ? List.of() : lines.stream().map(Line::getText).toList();
    }

    @Test
    void aBuiltInKeyWinsOverOneOfAnExtension() {
        ParserExtension notes = ParserExtensionBuilder.extension("radio").titlePageField("Notes", Place.HIDDEN).build();
        ParserResult r = parse("Title: The Door\nNotes: read slowly\n\nAnna waits.", notes);
        assertEquals(List.of("read slowly"), texts(r.content().getTitlepageLines().get(LineType.TITLEPAGE_LEFT)));
        assertTrue(r.content().getCustomTitlePageFields().isEmpty());
    }

}
