package at.hsol.fountainizer.parser;

import at.hsol.fountainizer.core.api.Options;
import at.hsol.fountainizer.core.api.parser.extension.ParserExtension;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** The parser keeps its extensions in the order of their ids, whatever order they came in (plugin spec, 9.1). */
class ParserExtensionOrderTest {

    private static ParserExtension extension(String id) {
        return ParserExtension.builder(id).build();
    }

    @Test
    void extensionsRunInTheOrderOfTheirIds() {
        FountainParser parser = new FountainParser(new Options() {},
                List.of(extension("c.radio"), extension("a.notes"), extension("b.music")));
        assertEquals(List.of("a.notes", "b.music", "c.radio"),
                parser.extensions().stream().map(ParserExtension::id).toList());
    }

    @Test
    void twoExtensionsMayNotHaveTheSameId() {
        assertThrows(IllegalArgumentException.class, () -> FountainParserFactory.create(new Options() {},
                List.of(extension("a.notes"), extension("a.notes"))));
    }
}
