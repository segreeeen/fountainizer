package at.felixb.fountainizer.ui.editorui.plugin;

import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.extension.CustomLineType;
import at.felixb.fountainizer.core.api.parser.extension.LineRule;
import at.felixb.fountainizer.core.api.parser.extension.ParserExtension;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.parser.extension.CustomLineTypeBuilder;
import at.felixb.fountainizer.parser.extension.ParserExtensionBuilder;
import at.felixb.fountainizer.plugin.Registration;
import at.felixb.fountainizer.plugin.component.Color;
import at.felixb.fountainizer.ui.editorui.editor.CustomTypeLook;
import at.felixb.fountainizer.ui.editorui.print.ScriptOptions;
import at.felixb.fountainizer.ui.editorui.script.ParserExtensions;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** The parser as a plugin sees it: the ids of its extensions, and parsing with them. */
class PluginParsingTest {

    private final ParserExtensions extensions = ParserExtensions.shared();
    /** The plugin "radio", whose extensions are taken away at once when it closes them. */
    private final PluginParsing parsing = new PluginParsing("radio", extensions,
            new PluginMarkers(Runnable::run, e -> { }), added -> added::close, e -> { });

    private static ParserExtension sounds(String id) {
        CustomLineType sound = CustomLineTypeBuilder.lineType(id + ".sound", "Sound").build();
        return ParserExtensionBuilder.extension(id).lineType(sound)
                .lineRule(LineRule.Place.BEFORE_BUILTIN, line -> line.text().startsWith("SOUND:")
                        ? Optional.of(line.match(sound, 6)) : Optional.empty())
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
            assertEquals(LineType.CUSTOM, typeOfLastLine(parsing.parse(script, ScriptOptions.DEFAULTS.toOptions())
                    .content()));
        } finally {
            added.close();
        }
        assertEquals(LineType.ACTION, typeOfLastLine(parsing.parse(script).content()));
    }

    @Test
    void colorsOfThePaletteFollowItAndFixedOnesStay() {
        CustomLineType sound = CustomLineTypeBuilder.lineType("radio.sound", "Sound").build();
        CustomLineType music = CustomLineTypeBuilder.lineType("radio.music", "Music").build();
        ParserExtension radio = ParserExtensionBuilder.extension("radio").lineType(sound).lineType(music).build();
        Registration added = parsing.addExtension(radio, Map.of("radio.sound", Color.TRANSITION,
                "radio.music", Color.hex("#3A7BD5")));
        try {
            assertEquals(List.of("-fe-transition", "#3a7bd5"),
                    extensions.customTypes().stream().map(CustomTypeLook::color).toList());
        } finally {
            added.close();
        }
        assertThrows(IllegalArgumentException.class,
                () -> parsing.addExtension(radio, Map.of("radio.noise", Color.ACCENT)));
        assertEquals(0, extensions.active().size());
    }
}
