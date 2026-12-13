package at.felixb.fountainizer.ui.editorui.editor;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.core.api.parser.Content;
import at.felixb.fountainizer.core.api.parser.extension.CustomLineType;
import at.felixb.fountainizer.core.api.parser.extension.InlineMarkup;
import at.felixb.fountainizer.core.api.parser.extension.LineRule;
import at.felixb.fountainizer.core.api.parser.extension.Match;
import at.felixb.fountainizer.core.api.parser.extension.ParserExtension;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.core.api.types.PageLayout;
import at.felixb.fountainizer.parser.FountainParserFactory;
import at.felixb.fountainizer.printer.pdf.PdfLayout;
import at.felixb.fountainizer.ui.editorui.settings.PageSetup;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Lines of the types of parser extensions in the editor: their classes, colors and layout. */
class CustomTypeStylesTest {

    private static final PageLayout.Spacing INDENTED = new PageLayout.Spacing(108, 0, 12, 0, PageLayout.Alignment.LEFT);
    private static final CustomLineType SOUND = CustomLineType.builder("radio.sound", "Sound").spacing(INDENTED)
            .bold().build();
    private static final CustomLineType NOTE = CustomLineType.builder("radio.note", "Note").italic().build();
    private static final ParserExtension RADIO = ParserExtension.builder("radio").lineType(SOUND)
            .lineRule(LineRule.Place.BEFORE_BUILTIN, line -> line.text().startsWith("SOUND:")
                    ? Optional.of(Match.of(SOUND, 6)) : Optional.empty())
            .build();
    private static final String TEXT = "Anna kommt.\n\nSOUND: Tür knarrt.";

    private static Content parse(String text) {
        return FountainParserFactory.create(new Options() { }, List.of(RADIO)).parse(text).content();
    }

    @Test
    void theClassesComeFromTheIdOfTheType() {
        assertEquals("line-custom-radio_sound", CustomTypeStyles.lineClass(SOUND));
        assertEquals("layout-custom-radio_sound", CustomTypeStyles.layoutClass(SOUND));
    }

    @Test
    void aLineOfACustomTypeHasTheClassesOfItsType() {
        List<StyledSpan> spans = new ScriptHighlighter().highlight(TEXT, parse(TEXT));
        assertEquals(List.of("line-action"), spans.getFirst().styles());
        assertEquals(List.of("line-custom-radio_sound"), spans.getLast().styles());
        assertEquals(Arrays.asList("layout-action", null, "layout-custom-radio_sound"),
                ScriptLayout.lineClasses(parse(TEXT), 3));
    }

    @Test
    void eachTypeHasItsColorAndTheEmphasisItIsPrintedWith() {
        String css = CustomTypeStyles.highlightCss(List.of(new CustomTypeLook(SOUND, "-fe-transition"),
                new CustomTypeLook(NOTE, "#3a7bd5")), List.of());
        String sound = css.substring(css.indexOf(".line-custom-radio_sound"), css.indexOf(".line-custom-radio_note"));
        String note = css.substring(css.indexOf(".line-custom-radio_note"));
        assertTrue(sound.contains("-fx-fill: -fe-transition;") && sound.contains("-fx-font-weight: bold;"), sound);
        assertFalse(sound.contains("italic"), sound);
        assertTrue(note.contains("-fx-fill: #3a7bd5;") && note.contains("-fx-font-style: italic;"), note);
    }

    @Test
    void theLayoutOfATypeIsThatOfThePrint() {
        PageLayout layout = PageLayout.standard();
        assertEquals(INDENTED, PageSetup.spacing(layout, SOUND));
        assertEquals(layout.spacing(LineType.ACTION), PageSetup.spacing(layout, NOTE));
        PageLayout.Spacing changed = new PageLayout.Spacing(30, 0, 0, 0, PageLayout.Alignment.RIGHT);
        assertEquals(changed, PageSetup.spacing(layout.withCustomSpacing("radio.sound", changed), SOUND));

        double character = 9;
        double scale = character / PdfLayout.CHARACTER_WIDTH;
        String css = ScriptLayout.css(layout, character, layout.columnWidth() * scale, -1, List.of(SOUND));
        String rule = css.substring(css.indexOf(".layout-custom-radio_sound {"));
        assertTrue(rule.contains(String.format(java.util.Locale.ROOT, "-fx-padding: %.1fpx 0.0px 0.0px %.1fpx;",
                12 * scale, 108 * scale)), rule);
        assertTrue(rule.contains("-fx-text-alignment: left;"), rule);
    }

    @Test
    void markupHasTheColorGivenToItAfterTheTypes() {
        InlineMarkup direction = InlineMarkup.of("radio.direction", "{{", "}}", InlineMarkup.Style.ITALIC);
        InlineMarkup aside = InlineMarkup.of("radio.aside", "<<", ">>", InlineMarkup.Style.HIDDEN);
        String css = CustomTypeStyles.highlightCss(List.of(new CustomTypeLook(SOUND, "-fe-transition")),
                List.of(new CustomMarkupLook(direction, Optional.of("-fe-heading")),
                        new CustomMarkupLook(aside, Optional.empty())));
        int markup = css.indexOf(".markup-custom-radio_direction {");
        assertTrue(markup > css.indexOf(".line-custom-radio_sound"), "the color of the markup wins: " + css);
        assertTrue(css.substring(markup).contains("-fx-fill: -fe-heading;"), css);
        assertFalse(css.contains("markup-custom-radio_aside"), "without a color the markup has no rule: " + css);
    }
}
