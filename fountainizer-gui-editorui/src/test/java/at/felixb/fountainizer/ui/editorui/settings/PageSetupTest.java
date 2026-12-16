package at.felixb.fountainizer.ui.editorui.settings;

import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.ui.editorui.settings.PageSetup;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The page layout of all scripts in the settings file: a template, or own values in mm. */
class PageSetupTest {

    @TempDir
    Path directory;

    @Test
    void withoutAFileFountainizerOnLetter() {
        assertEquals(PageSetup.defaults(), PageSetup.load(directory.resolve("settings.properties")));
        assertEquals(ScriptPageLayout.standard(), PageSetup.defaults().layout());
    }

    @Test
    void aTemplateOnOtherPaper() throws IOException {
        Path file = Files.writeString(directory.resolve("settings.properties"), """
                page.paper=a4
                page.template=hollywood
                page.dialogue.left=1
                """);
        // values in the file do not count for a template
        assertEquals(PageSetup.of(ScriptPageLayout.Template.HOLLYWOOD, ScriptPageLayout.Paper.A4),
                PageSetup.load(file));
    }

    @Test
    void ownValuesAreReadBack() {
        Path file = directory.resolve("settings.properties");
        ScriptPageLayout layout = ScriptPageLayout.of(ScriptPageLayout.Template.HOLLYWOOD, ScriptPageLayout.Paper.A5)
                .withMargins(new ScriptPageLayout.Margins(PageSetup.toPoints(20), PageSetup.toPoints(15),
                        PageSetup.toPoints(25), PageSetup.toPoints(30)))
                .withSpacing(LineType.HEADING, new ScriptPageLayout.Spacing(PageSetup.toPoints(5), 0,
                        PageSetup.toPoints(4), 0, ScriptPageLayout.Alignment.CENTER));
        new PageSetup(null, layout).save(file);

        PageSetup loaded = PageSetup.load(file);
        assertNull(loaded.template());
        assertEquals(ScriptPageLayout.Paper.A5, loaded.layout().paper());
        assertEquals(PageSetup.toPoints(30), loaded.layout().margins().left(), 0.01);
        assertEquals(ScriptPageLayout.Alignment.CENTER, loaded.layout().spacing(LineType.HEADING).alignment());
        assertEquals(PageSetup.toPoints(4), loaded.layout().spacing(LineType.HEADING).before(), 0.01);
        for (LineType type : ScriptPageLayout.ELEMENTS) {
            assertEquals(layout.spacing(type).left(), loaded.layout().spacing(type).left(), 0.01, type.name());
            assertEquals(layout.spacing(type).right(), loaded.layout().spacing(type).right(), 0.01, type.name());
        }
    }

    @Test
    void whereTheNumbersStandIsReadBack() {
        Path file = directory.resolve("settings.properties");
        ScriptPageLayout layout = ScriptPageLayout.standard().withNumberPlace(LineType.ACTION,
                new ScriptPageLayout.NumberPlace(ScriptPageLayout.NumberSide.RIGHT, PageSetup.toPoints(12)));
        new PageSetup(null, layout).save(file);

        ScriptPageLayout loaded = PageSetup.load(file).layout();
        assertEquals(ScriptPageLayout.NumberSide.RIGHT, loaded.numberPlace(LineType.ACTION).side());
        assertEquals(PageSetup.toPoints(12), loaded.numberPlace(LineType.ACTION).gap(), 0.01);
        assertEquals(ScriptPageLayout.NumberSide.BOTH, loaded.numberPlace(LineType.HEADING).side());
        assertEquals(ScriptPageLayout.NumberSide.LEFT, loaded.numberPlace(LineType.CHARACTER).side());
    }

    @Test
    void wrongValuesGiveTheStandard() throws IOException {
        Path file = Files.writeString(directory.resolve("settings.properties"), """
                page.paper=papyrus
                page.template=custom
                page.margin.left=-5
                page.action.right=wide
                page.dialogue.align=justified
                """);
        ScriptPageLayout loaded = PageSetup.load(file).layout();
        ScriptPageLayout standard = ScriptPageLayout.standard();
        assertEquals(ScriptPageLayout.Paper.LETTER, loaded.paper());
        assertEquals(standard.margins().left(), loaded.margins().left(), 0.01);
        assertEquals(standard.spacing(LineType.ACTION), loaded.spacing(LineType.ACTION));
        assertEquals(standard.spacing(LineType.DIALOGUE).alignment(), loaded.spacing(LineType.DIALOGUE).alignment());
    }

    @Test
    void otherPaperKeepsOwnValuesButLaysOutATemplateAnew() {
        PageSetup own = new PageSetup(null, ScriptPageLayout.standard().withMargins(new ScriptPageLayout.Margins(1, 2,
                3, 4)));
        assertEquals(4, own.withPaper(ScriptPageLayout.Paper.A4).layout().margins().left());
        assertEquals(PageSetup.of(ScriptPageLayout.Template.HOLLYWOOD, ScriptPageLayout.Paper.A4),
                PageSetup.of(ScriptPageLayout.Template.HOLLYWOOD, ScriptPageLayout.Paper.LETTER)
                        .withPaper(ScriptPageLayout.Paper.A4));
    }

    private static final ScriptPageLayout.Spacing WIDE = new ScriptPageLayout.Spacing(PageSetup.toPoints(10),
            PageSetup.toPoints(20), PageSetup.toPoints(3), PageSetup.toPoints(4), ScriptPageLayout.Alignment.RIGHT);

    @Test
    void theSpacingOfACustomTypeIsReadBackWithATemplate() {
        Path file = directory.resolve("settings.properties");
        PageSetup setup = PageSetup.of(ScriptPageLayout.Template.HOLLYWOOD, ScriptPageLayout.Paper.A4)
                .withCustomSpacing("radio.sound", WIDE);
        setup.save(file);

        PageSetup loaded = PageSetup.load(file);
        assertEquals(ScriptPageLayout.Template.HOLLYWOOD, loaded.template());
        ScriptPageLayout.Spacing read = loaded.layout().customSpacings().get("radio.sound");
        assertEquals(WIDE.left(), read.left(), 0.01);
        assertEquals(WIDE.right(), read.right(), 0.01);
        assertEquals(WIDE.before(), read.before(), 0.01);
        assertEquals(WIDE.after(), read.after(), 0.01);
        assertEquals(ScriptPageLayout.Alignment.RIGHT, read.alignment());
    }

    @Test
    void customTypesOfPluginsThatAreNotActiveAreKept() throws IOException {
        Path file = Files.writeString(directory.resolve("settings.properties"), """
                page.template=fountainizer
                page.custom.other.plugin.note.left=5
                page.custom.other.plugin.note.align=center
                """);
        // the setup is changed while the plugin of other.plugin.note is not active
        PageSetup.load(file).withCustomSpacing("radio.sound", WIDE).save(file);

        Properties saved = SettingsFile.read(file);
        assertEquals("5.00", saved.getProperty("page.custom.other.plugin.note.left"));
        assertEquals("center", saved.getProperty("page.custom.other.plugin.note.align"));
        assertEquals("10.00", saved.getProperty("page.custom.radio.sound.left"));
    }

    @Test
    void aMissingValueOfACustomTypeIsThatOfAction() throws IOException {
        Path file = Files.writeString(directory.resolve("settings.properties"), """
                page.template=hollywood
                page.custom.radio.sound.before=7
                page.custom.radio.sound.align=wrong
                """);
        ScriptPageLayout.Spacing read = PageSetup.load(file).layout().customSpacings().get("radio.sound");
        ScriptPageLayout.Spacing action = ScriptPageLayout.of(ScriptPageLayout.Template.HOLLYWOOD,
                ScriptPageLayout.Paper.LETTER)
                .spacing(LineType.ACTION);
        assertEquals(PageSetup.toPoints(7), read.before(), 0.01);
        assertEquals(action.left(), read.left(), 0.01);
        assertEquals(action.alignment(), read.alignment());
    }

    @Test
    void theDefaultRemovesTheEntriesOfTheType() {
        Path file = directory.resolve("settings.properties");
        PageSetup setup = PageSetup.defaults().withCustomSpacing("radio.sound", WIDE);
        setup.save(file);
        PageSetup reset = PageSetup.load(file).withCustomSpacing("radio.sound", null);
        reset.save(file);

        assertTrue(PageSetup.load(file).layout().customSpacings().isEmpty());
        assertEquals(PageSetup.defaults(), PageSetup.load(file));
    }

    @Test
    void customSpacingsStayWhenTemplateOrPaperChange() {
        PageSetup setup = PageSetup.of(ScriptPageLayout.Template.FOUNTAINIZER, ScriptPageLayout.Paper.LETTER)
                .withCustomSpacing("radio.sound", WIDE);
        assertEquals(ScriptPageLayout.Template.FOUNTAINIZER, setup.template());

        PageSetup hollywood = setup.withTemplate(ScriptPageLayout.Template.HOLLYWOOD);
        assertEquals(ScriptPageLayout.Template.HOLLYWOOD, hollywood.template());
        assertEquals(WIDE, hollywood.layout().customSpacings().get("radio.sound"));
        assertEquals(ScriptPageLayout.of(ScriptPageLayout.Template.HOLLYWOOD, ScriptPageLayout.Paper.LETTER).margins(),
                hollywood.layout().margins());

        assertEquals(WIDE, hollywood.withPaper(ScriptPageLayout.Paper.A5).layout().customSpacings().get("radio.sound"));
        PageSetup own = new PageSetup(null, setup.layout());
        assertEquals(WIDE, own.withPaper(ScriptPageLayout.Paper.A5).layout().customSpacings().get("radio.sound"));
    }

    @Test
    void theHeaderIsSavedAndReadBack() {
        ScriptPageLayout.HeaderFooter header = new ScriptPageLayout.HeaderFooter(true, 1.5F, 0,
                new at.felixb.fountainizer.ui.editorui.common.Colour(
                0xee, 0xdd, 0xcc), java.util.Map.of(ScriptPageLayout.HeaderFooter.Place.HEADER_CENTER,
                        ScriptPageLayout.HeaderFooter.Field.TITLE,
                ScriptPageLayout.HeaderFooter.Place.FOOTER_RIGHT, ScriptPageLayout.HeaderFooter.Field.DRAFT_DATE));
        PageSetup setup = PageSetup.of(ScriptPageLayout.Template.HOLLYWOOD, ScriptPageLayout.Paper.A4)
                .withHeaderFooter(header);
        assertEquals(ScriptPageLayout.Template.HOLLYWOOD, setup.template(),
                "the header does not make the values own ones");
        Path file = directory.resolve("settings.properties");
        setup.save(file);
        assertEquals(setup, PageSetup.load(file));
    }

    @Test
    void theHeaderStaysWithAnotherTemplateOrPaper() {
        ScriptPageLayout.HeaderFooter header = ScriptPageLayout.HeaderFooter.NONE.withPrinted(true);
        PageSetup setup = PageSetup.defaults().withHeaderFooter(header);
        assertEquals(header, setup.withTemplate(ScriptPageLayout.Template.HOLLYWOOD).layout().headerFooter());
        assertEquals(header, setup.withPaper(ScriptPageLayout.Paper.A5).layout().headerFooter());
        assertEquals(header, setup.withCustomSpacing("x", new ScriptPageLayout.Spacing(0, 0, 0, 0,
                ScriptPageLayout.Alignment.LEFT)).layout().headerFooter());
    }

    @Test
    void anUnreadableHeaderIsNone() throws IOException {
        Path file = Files.writeString(directory.resolve("settings.properties"), """
                page.headerFooter=true
                page.headerFooter.lineAbove=-3
                page.headerFooter.background=blue
                """);
        assertEquals(ScriptPageLayout.HeaderFooter.NONE.withPrinted(true), PageSetup.load(file).layout()
                .headerFooter());
    }

    @Test
    void thePlacesOfTheHeader() throws IOException {
        Path file = Files.writeString(directory.resolve("settings.properties"), """
                page.headerFooter=true
                page.header.left=none
                page.header.center=page_number
                page.footer.right=draft_date
                page.footer.left=nonsense
                """);
        assertEquals(java.util.Map.of(ScriptPageLayout.HeaderFooter.Place.HEADER_CENTER,
                ScriptPageLayout.HeaderFooter.Field.PAGE_NUMBER,
                ScriptPageLayout.HeaderFooter.Place.FOOTER_RIGHT, ScriptPageLayout.HeaderFooter.Field.DRAFT_DATE),
                PageSetup.load(file).layout().headerFooter().fields(), "named places only; unknown contents are empty");
        Path older = Files.writeString(directory.resolve("older.properties"), "page.headerFooter=true\n");
        assertEquals(ScriptPageLayout.HeaderFooter.NONE.fields(), PageSetup.load(older).layout().headerFooter()
                .fields(),
                "without places: the title and the page number");
    }
}

