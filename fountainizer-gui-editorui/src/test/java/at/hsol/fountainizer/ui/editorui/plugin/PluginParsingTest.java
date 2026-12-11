package at.hsol.fountainizer.ui.editorui.plugin;

import at.hsol.fountainizer.core.api.Options;
import at.hsol.fountainizer.core.api.parser.Line;
import at.hsol.fountainizer.core.api.parser.extension.CustomLineType;
import at.hsol.fountainizer.core.api.parser.extension.LineRule;
import at.hsol.fountainizer.core.api.parser.extension.Match;
import at.hsol.fountainizer.core.api.parser.extension.ParserExtension;
import at.hsol.fountainizer.core.api.types.LineType;
import at.hsol.fountainizer.plugin.Registration;
import at.hsol.fountainizer.ui.editorui.script.ParserExtensions;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** The parser as a plugin sees it: the ids of its extensions, and parsing with them. */
class PluginParsingTest {

    private final ParserExtensions extensions = ParserExtensions.shared();
    /** The plugin "radio", whose extensions are taken away at once when it closes them. */
    private final PluginParsing parsing = new PluginParsing("radio", extensions, added -> added::close, e -> { });

    private static ParserExtension sounds(String id) {
        CustomLineType sound = CustomLineType.builder(id + ".sound", "Sound").build();
        return ParserExtension.builder(id).lineType(sound)
                .lineRule(LineRule.Place.BEFORE_BUILTIN, line -> line.text().startsWith("SOUND:")
                        ? Optional.of(Match.of(sound, 6)) : Optional.empty())
                .build();
    }

    private static LineType typeOfLastLine(Iterable<Line> content) {
        LineType type = null;
        for (Line line : content) {
            type = line.getLineType();
        }
        return type;
    }

    @Test
    void theIdOfAnExtensionStartsWithTheIdOfThePlugin() {
        assertThrows(IllegalArgumentException.class, () -> parsing.addExtension(sounds("television")));
        assertThrows(IllegalArgumentException.class, () -> parsing.addExtension(sounds("radioshow")));
        parsing.addExtension(sounds("radio")).close();
        parsing.addExtension(sounds("radio.music")).close();
        assertEquals(0, extensions.active().size());
    }

    @Test
    void textIsParsedWithTheExtensionsOfThePlugins() {
        String script = "Jim sits.\n\nSOUND: A door creaks.";
        Registration added = parsing.addExtension(sounds("radio"));
        try {
            assertEquals(LineType.CUSTOM, typeOfLastLine(parsing.parse(script).content()));
            assertEquals(LineType.CUSTOM, typeOfLastLine(parsing.parse(script, new Options() { }).content()));
        } finally {
            added.close();
        }
        assertEquals(LineType.ACTION, typeOfLastLine(parsing.parse(script).content()));
    }
}
