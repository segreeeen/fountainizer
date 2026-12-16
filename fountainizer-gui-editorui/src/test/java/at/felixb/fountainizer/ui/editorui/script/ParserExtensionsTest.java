package at.felixb.fountainizer.ui.editorui.script;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.parser.extension.CustomLineType;
import at.felixb.fountainizer.core.api.parser.extension.InlineMarkup;
import at.felixb.fountainizer.core.api.parser.extension.LineRule;
import at.felixb.fountainizer.core.api.parser.extension.ParserExtension;
import at.felixb.fountainizer.core.api.parser.extension.TitlePageField;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.parser.extension.CustomLineTypeBuilder;
import at.felixb.fountainizer.parser.extension.ParserExtensionBuilder;
import at.felixb.fountainizer.parser.extension.ParserExtensionException;
import at.felixb.fountainizer.ui.editorui.extension.Registration;
import at.felixb.fountainizer.ui.editorui.print.ScriptOptions;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** The set of parser extensions of the editor: adding, taking away, and an extension that fails. */
class ParserExtensionsTest {

    private static final Options OPTIONS = ScriptOptions.DEFAULTS.toOptions();
    private static final String SCRIPT = "Jim sits.\n\nSOUND: A door creaks.\n";

    /** An extension that makes lines starting with {@code SOUND:} a type of its own. */
    private static ParserExtension sounds(String id) {
        CustomLineType sound = CustomLineTypeBuilder.lineType(id + ".sound", "Sound").build();
        return ParserExtensionBuilder.extension(id).lineType(sound)
                .lineRule(LineRule.Place.BEFORE_BUILTIN, line -> line.text().startsWith("SOUND:")
                        ? Optional.of(line.match(sound, 6)) : Optional.empty())
                .build();
    }

    /** An extension whose rule throws on every line. */
    private static ParserExtension broken(String id) {
        return ParserExtensionBuilder.extension(id).lineRule(LineRule.Place.BEFORE_BUILTIN, line -> {
            throw new IllegalStateException("broken");
        }).build();
    }

    private static List<LineType> types(ParserResult result) {
        List<LineType> types = new ArrayList<>();
        for (Line line : result.content()) {
            types.add(line.getLineType());
        }
        return types;
    }

    @Test
    void anAddedExtensionIsUsedUntilItIsTakenAway() {
        ParserExtensions extensions = new ParserExtensions();
        AtomicInteger changes = new AtomicInteger();
        extensions.onChange(changes::incrementAndGet);

        Registration added = extensions.add(sounds("radio"), e -> { });
        assertEquals(LineType.CUSTOM, types(extensions.parse(OPTIONS, SCRIPT)).get(2));
        added.close();
        added.close();

        assertEquals(LineType.ACTION, types(extensions.parse(OPTIONS, SCRIPT)).get(2));
        assertEquals(2, changes.get());
    }

    @Test
    void extensionsAreInTheOrderOfTheirIdsAndEachIdOnlyOnce() {
        ParserExtensions extensions = new ParserExtensions();
        extensions.add(sounds("zeta"), e -> { });
        extensions.add(sounds("alpha"), e -> { });

        assertEquals(List.of("alpha", "zeta"), extensions.active().stream().map(ParserExtension::id).toList());
        assertThrows(IllegalArgumentException.class, () -> extensions.add(sounds("alpha"), e -> { }));
    }

    @Test
    void anExtensionThatFailsIsTakenAwayAndTheTextIsParsedWithoutIt() {
        ParserExtensions extensions = new ParserExtensions();
        List<ParserExtensionException> failures = new ArrayList<>();
        AtomicInteger changes = new AtomicInteger();
        extensions.add(sounds("radio"), e -> { });
        extensions.add(broken("broken"), failures::add);
        extensions.onChange(changes::incrementAndGet);

        ParserResult result = extensions.parse(OPTIONS, SCRIPT);

        assertEquals(LineType.CUSTOM, types(result).get(2));
        assertEquals(List.of("broken"), failures.stream().map(ParserExtensionException::extensionId).toList());
        assertEquals(List.of("radio"), extensions.active().stream().map(ParserExtension::id).toList());
        assertEquals(1, changes.get());
        extensions.parse(OPTIONS, SCRIPT);
        assertEquals(1, failures.size());
    }

    @Test
    void eachTypeHasTheColorGivenToItElseThatOfAction() {
        ParserExtensions extensions = new ParserExtensions();
        CustomLineType music = CustomLineTypeBuilder.lineType("radio.music", "Music").build();
        ParserExtension radio = ParserExtensionBuilder.extension("radio")
                .lineType(CustomLineTypeBuilder.lineType("radio.sound", "Sound").build())
                .lineType(music)
                .build();
        extensions.add(radio, Map.of("radio.music", "-fe-transition"), e -> { });

        assertEquals(List.of("radio.sound " + ParserExtensions.DEFAULT_COLOR, "radio.music -fe-transition"),
                extensions.customTypes().stream().map(look -> look.type().id() + " " + look.color()).toList());
        assertThrows(IllegalArgumentException.class,
                () -> extensions.add(sounds("other"), Map.of("radio.music", "#000000"), e -> { }));
    }

    @Test
    void titlePageKeysAreThoseTheParserUses() {
        ParserExtensions extensions = new ParserExtensions();
        extensions.add(ParserExtensionBuilder.extension("zeta")
                .titlePageField("Narrator", TitlePageField.Place.CENTERED)
                .titlePageField("Studio", TitlePageField.Place.HIDDEN).build(), e -> { });
        extensions.add(ParserExtensionBuilder.extension("alpha")
                .titlePageField("Draft Date", TitlePageField.Place.LEFT)
                .titlePageField("narrator", TitlePageField.Place.LEFT).build(), e -> { });

        // a built-in key wins; of the same key (case does not count) only the first by id
        assertEquals(List.of("narrator:alpha", "Studio:zeta"), extensions.titlePageFields().stream()
                .map(field -> field.field().key() + ":" + field.extensionId()).toList());
    }

    @Test
    void markupHasTheColorGivenToItElseNone() {
        ParserExtensions extensions = new ParserExtensions();
        ParserExtension radio = ParserExtensionBuilder.extension("radio")
                .inlineMarkup("radio.direction", "{{", "}}", InlineMarkup.Style.ITALIC)
                .inlineMarkup("radio.aside", "<<", ">>", InlineMarkup.Style.HIDDEN)
                .build();
        extensions.add(radio, Map.of("radio.aside", "-fe-heading"), e -> { });

        assertEquals(List.of("radio.direction Optional.empty", "radio.aside Optional[-fe-heading]"),
                extensions.customMarkups().stream().map(look -> look.markup().id() + " " + look.color()).toList());
        assertThrows(IllegalArgumentException.class,
                () -> extensions.add(sounds("other"), Map.of("radio.aside", "#000000"), e -> { }));
    }

    @Test
    void thePluginsUsedAreThoseWhoseExtensionsFoundSomething() {
        ParserExtensions extensions = new ParserExtensions();
        extensions.add("at.sounds", sounds("at.sounds"), Map.of(), e -> { });
        extensions.add("at.radio", ParserExtensionBuilder.extension("at.radio")
                .titlePageField("Narrator", TitlePageField.Place.CENTERED)
                .inlineMarkup("at.radio.direction", "{{", "}}", InlineMarkup.Style.ITALIC).build(), Map.of(), e -> { });
        extensions.add("at.unused", ParserExtensionBuilder.extension("at.unused")
                .inlineMarkup("at.unused.loud", "^^", "^^", InlineMarkup.Style.BOLD).build(), Map.of(), e -> { });
        extensions.add(sounds("other"), e -> { }); // no plugin added it

        assertEquals(Set.of("at.sounds"), extensions.usedPlugins(extensions.parse(OPTIONS, SCRIPT)));
        assertEquals(Set.of("at.radio"), extensions.usedPlugins(extensions.parse(OPTIONS,
                "Title: Radio\nNarrator: Anna\n\nJim sits.\n")));
        assertEquals(Set.of("at.radio"), extensions.usedPlugins(extensions.parse(OPTIONS,
                "Jim sits {{slowly}}.\n")));
        assertEquals(Set.of(), extensions.usedPlugins(extensions.parse(OPTIONS, "Jim sits.\n")));
    }
}
