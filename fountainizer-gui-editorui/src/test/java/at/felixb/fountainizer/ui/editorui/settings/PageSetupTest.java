package at.felixb.fountainizer.ui.editorui.settings;

import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.core.api.types.PageLayout;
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
        assertEquals(PageLayout.standard(), PageSetup.defaults().layout());
    }

    @Test
    void aTemplateOnOtherPaper() throws IOException {
        Path file = Files.writeString(directory.resolve("settings.properties"), """
                page.paper=a4
                page.template=hollywood
                page.dialogue.left=1
                """);
        // values in the file do not count for a template
        assertEquals(PageSetup.of(PageLayout.Template.HOLLYWOOD, PageLayout.Paper.A4), PageSetup.load(file));
    }

    @Test
    void ownValuesAreReadBack() {
        Path file = directory.resolve("settings.properties");
        PageLayout layout = PageLayout.of(PageLayout.Template.HOLLYWOOD, PageLayout.Paper.A5)
                .withMargins(new PageLayout.Margins(PageSetup.toPoints(20), PageSetup.toPoints(15),
                        PageSetup.toPoints(25), PageSetup.toPoints(30)))
                .withSpacing(LineType.HEADING, new PageLayout.Spacing(PageSetup.toPoints(5), 0,
                        PageSetup.toPoints(4), 0, PageLayout.Alignment.CENTER));
        new PageSetup(null, layout).save(file);

        PageSetup loaded = PageSetup.load(file);
        assertNull(loaded.template());
        assertEquals(PageLayout.Paper.A5, loaded.layout().paper());
        assertEquals(PageSetup.toPoints(30), loaded.layout().margins().left(), 0.01);
        assertEquals(PageLayout.Alignment.CENTER, loaded.layout().spacing(LineType.HEADING).alignment());
        assertEquals(PageSetup.toPoints(4), loaded.layout().spacing(LineType.HEADING).before(), 0.01);
        for (LineType type : PageLayout.ELEMENTS) {
            assertEquals(layout.spacing(type).left(), loaded.layout().spacing(type).left(), 0.01, type.name());
            assertEquals(layout.spacing(type).right(), loaded.layout().spacing(type).right(), 0.01, type.name());
        }
    }

    @Test
    void whereTheNumbersStandIsReadBack() {
        Path file = directory.resolve("settings.properties");
        PageLayout layout = PageLayout.standard().withNumberPlace(LineType.ACTION,
                new PageLayout.NumberPlace(PageLayout.NumberSide.RIGHT, PageSetup.toPoints(12)));
        new PageSetup(null, layout).save(file);

        PageLayout loaded = PageSetup.load(file).layout();
        assertEquals(PageLayout.NumberSide.RIGHT, loaded.numberPlace(LineType.ACTION).side());
        assertEquals(PageSetup.toPoints(12), loaded.numberPlace(LineType.ACTION).gap(), 0.01);
        assertEquals(PageLayout.NumberSide.BOTH, loaded.numberPlace(LineType.HEADING).side());
        assertEquals(PageLayout.NumberSide.LEFT, loaded.numberPlace(LineType.CHARACTER).side());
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
        PageLayout loaded = PageSetup.load(file).layout();
        PageLayout standard = PageLayout.standard();
        assertEquals(PageLayout.Paper.LETTER, loaded.paper());
        assertEquals(standard.margins().left(), loaded.margins().left(), 0.01);
        assertEquals(standard.spacing(LineType.ACTION), loaded.spacing(LineType.ACTION));
        assertEquals(standard.spacing(LineType.DIALOGUE).alignment(), loaded.spacing(LineType.DIALOGUE).alignment());
    }

    @Test
    void otherPaperKeepsOwnValuesButLaysOutATemplateAnew() {
        PageSetup own = new PageSetup(null, PageLayout.standard().withMargins(new PageLayout.Margins(1, 2, 3, 4)));
        assertEquals(4, own.withPaper(PageLayout.Paper.A4).layout().margins().left());
        assertEquals(PageSetup.of(PageLayout.Template.HOLLYWOOD, PageLayout.Paper.A4),
                PageSetup.of(PageLayout.Template.HOLLYWOOD, PageLayout.Paper.LETTER).withPaper(PageLayout.Paper.A4));
    }

    private static final PageLayout.Spacing WIDE = new PageLayout.Spacing(PageSetup.toPoints(10),
            PageSetup.toPoints(20), PageSetup.toPoints(3), PageSetup.toPoints(4), PageLayout.Alignment.RIGHT);

    @Test
    void theSpacingOfACustomTypeIsReadBackWithATemplate() {
        Path file = directory.resolve("settings.properties");
        PageSetup setup = PageSetup.of(PageLayout.Template.HOLLYWOOD, PageLayout.Paper.A4)
                .withCustomSpacing("radio.sound", WIDE);
        setup.save(file);

        PageSetup loaded = PageSetup.load(file);
        assertEquals(PageLayout.Template.HOLLYWOOD, loaded.template());
        PageLayout.Spacing read = loaded.layout().customSpacings().get("radio.sound");
        assertEquals(WIDE.left(), read.left(), 0.01);
        assertEquals(WIDE.right(), read.right(), 0.01);
        assertEquals(WIDE.before(), read.before(), 0.01);
        assertEquals(WIDE.after(), read.after(), 0.01);
        assertEquals(PageLayout.Alignment.RIGHT, read.alignment());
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
        PageLayout.Spacing read = PageSetup.load(file).layout().customSpacings().get("radio.sound");
        PageLayout.Spacing action = PageLayout.of(PageLayout.Template.HOLLYWOOD, PageLayout.Paper.LETTER)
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
        PageSetup setup = PageSetup.of(PageLayout.Template.FOUNTAINIZER, PageLayout.Paper.LETTER)
                .withCustomSpacing("radio.sound", WIDE);
        assertEquals(PageLayout.Template.FOUNTAINIZER, setup.template());

        PageSetup hollywood = setup.withTemplate(PageLayout.Template.HOLLYWOOD);
        assertEquals(PageLayout.Template.HOLLYWOOD, hollywood.template());
        assertEquals(WIDE, hollywood.layout().customSpacings().get("radio.sound"));
        assertEquals(PageLayout.of(PageLayout.Template.HOLLYWOOD, PageLayout.Paper.LETTER).margins(),
                hollywood.layout().margins());

        assertEquals(WIDE, hollywood.withPaper(PageLayout.Paper.A5).layout().customSpacings().get("radio.sound"));
        PageSetup own = new PageSetup(null, setup.layout());
        assertEquals(WIDE, own.withPaper(PageLayout.Paper.A5).layout().customSpacings().get("radio.sound"));
    }

    @Test
    void theHeaderIsSavedAndReadBack() {
        PageLayout.HeaderFooter header = new PageLayout.HeaderFooter(true, 1.5F, 0, new at.felixb.fountainizer.core.api.types.Rgb(
                0xee, 0xdd, 0xcc), java.util.Map.of(PageLayout.HeaderFooter.Place.HEADER_CENTER, PageLayout.HeaderFooter.Field.TITLE,
                PageLayout.HeaderFooter.Place.FOOTER_RIGHT, PageLayout.HeaderFooter.Field.DRAFT_DATE));
        PageSetup setup = PageSetup.of(PageLayout.Template.HOLLYWOOD, PageLayout.Paper.A4).withHeaderFooter(header);
        assertEquals(PageLayout.Template.HOLLYWOOD, setup.template(), "the header does not make the values own ones");
        Path file = directory.resolve("settings.properties");
        setup.save(file);
        assertEquals(setup, PageSetup.load(file));
    }

    @Test
    void theHeaderStaysWithAnotherTemplateOrPaper() {
        PageLayout.HeaderFooter header = PageLayout.HeaderFooter.NONE.withPrinted(true);
        PageSetup setup = PageSetup.defaults().withHeaderFooter(header);
        assertEquals(header, setup.withTemplate(PageLayout.Template.HOLLYWOOD).layout().headerFooter());
        assertEquals(header, setup.withPaper(PageLayout.Paper.A5).layout().headerFooter());
        assertEquals(header, setup.withCustomSpacing("x", new PageLayout.Spacing(0, 0, 0, 0,
                PageLayout.Alignment.LEFT)).layout().headerFooter());
    }

    @Test
    void anUnreadableHeaderIsNone() throws IOException {
        Path file = Files.writeString(directory.resolve("settings.properties"), """
                page.headerFooter=true
                page.headerFooter.lineAbove=-3
                page.headerFooter.background=blue
                """);
        assertEquals(PageLayout.HeaderFooter.NONE.withPrinted(true), PageSetup.load(file).layout().headerFooter());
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
        assertEquals(java.util.Map.of(PageLayout.HeaderFooter.Place.HEADER_CENTER, PageLayout.HeaderFooter.Field.PAGE_NUMBER,
                PageLayout.HeaderFooter.Place.FOOTER_RIGHT, PageLayout.HeaderFooter.Field.DRAFT_DATE),
                PageSetup.load(file).layout().headerFooter().fields(), "named places only; unknown contents are empty");
        Path older = Files.writeString(directory.resolve("older.properties"), "page.headerFooter=true\n");
        assertEquals(PageLayout.HeaderFooter.NONE.fields(), PageSetup.load(older).layout().headerFooter().fields(),
                "without places: the title and the page number");
    }
}

