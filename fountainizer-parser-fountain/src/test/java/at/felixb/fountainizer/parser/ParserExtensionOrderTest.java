package at.felixb.fountainizer.parser;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.core.api.parser.extension.ParserExtension;
import at.felixb.fountainizer.parser.extension.ParserExtensionBuilder;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** The parser keeps its extensions in the order of their ids, whatever order they came in. */
class ParserExtensionOrderTest {

    private static ParserExtension extension(String id) {
        return ParserExtensionBuilder.extension(id).build();
    }

    @Test
    void extensionsRunInTheOrderOfTheirIds() {
        FountainParser parser = new FountainParser(new TestOptions(), null,
                List.of(extension("c.radio"), extension("a.notes"), extension("b.music")));
        assertEquals(List.of("a.notes", "b.music", "c.radio"),
                parser.extensions().stream().map(ParserExtension::id).toList());
    }

    @Test
    void twoExtensionsMayNotHaveTheSameId() {
        assertThrows(IllegalArgumentException.class, () -> FountainParserFactory.create(new TestOptions(),
                List.of(extension("a.notes"), extension("a.notes"))));
    }
}
