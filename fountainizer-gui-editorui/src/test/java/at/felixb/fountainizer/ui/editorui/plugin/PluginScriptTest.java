package at.felixb.fountainizer.ui.editorui.plugin;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.types.CharacterPageDetail;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.plugin.script.Outline;
import at.felixb.fountainizer.plugin.script.ScriptOptions;
import at.felixb.fountainizer.ui.editorui.script.Parsers;
import at.felixb.fountainizer.ui.editorui.text.ScriptOutline;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** What a plugin reads of a script beyond its text: the outline, the line at a place and the options. */
class PluginScriptTest {

    private static final String TEXT = "INT. KITCHEN - DAY\n\nJIM\nHi.\n\nANNA\nHo.\n\nJIM\nBye.\n";

    private static ParserResult parse(String text) {
        return Parsers.create(at.felixb.fountainizer.ui.editorui.print.ScriptOptions.DEFAULTS.toOptions()).parse(text);
    }

    @Test
    void theOutlineHasTheScenesAndCharactersAsTheDetailsShowThem() {
        Outline outline = PluginScript.toPlugin(ScriptOutline.of(parse(TEXT)));

        assertEquals(List.of(new Outline.Scene(1, 0, "INT. KITCHEN - DAY", List.of("JIM", "ANNA"))),
                outline.scenes());
        assertEquals(List.of(new Outline.CharacterEntry("ANNA", List.of(5)),
                new Outline.CharacterEntry("JIM", List.of(2, 8))), outline.characters(), "by name");
        assertEquals(2, outline.characters().getLast().takes());
    }

    @Test
    void theLineAtAPlaceHasItsType() {
        ParserResult parsed = parse(TEXT);

        assertEquals(Optional.of(LineType.HEADING),
                PluginScript.lineAt(TEXT, parsed, 3).map(line -> line.getLineType()));
        assertEquals(Optional.of(LineType.DIALOGUE),
                PluginScript.lineAt(TEXT, parsed, TEXT.indexOf("Hi.") + 3).map(line -> line.getLineType()),
                "at the end of the line");
        assertEquals(Optional.of(LineType.CHARACTER),
                PluginScript.lineAt(TEXT, parsed, TEXT.indexOf("ANNA")).map(line -> line.getLineType()));
        assertEquals(Optional.empty(), PluginScript.lineAt(TEXT + "\n\nNEW", parsed, TEXT.length() + 3),
                "not parsed yet");
    }

    @Test
    void theOptionsAsAPluginSeesThem() {
        ScriptOptions options = PluginScript.toPlugin(at.felixb.fountainizer.ui.editorui.print.ScriptOptions.of(
                Map.of("Options", "no title page, characters by takes, highlight JIM, characters without gender",
                        "Plugins", "at.example.sounds")));

        assertEquals(new ScriptOptions(false, true, Options.SortMode.BY_TAKE_COUNT, true, true, Optional.of("JIM"),
                Set.of(CharacterPageDetail.TRAITS, CharacterPageDetail.BACKGROUND), Set.of("at.example.sounds")),
                options);
        assertEquals(Optional.empty(), PluginScript.toPlugin(
                at.felixb.fountainizer.ui.editorui.print.ScriptOptions.DEFAULTS).highlight(), "nobody highlighted");
    }
}
