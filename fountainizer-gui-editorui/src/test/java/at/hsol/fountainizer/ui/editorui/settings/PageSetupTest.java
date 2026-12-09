package at.hsol.fountainizer.ui.editorui.settings;

import at.hsol.fountainizer.core.api.types.LineType;
import at.hsol.fountainizer.core.api.types.PageLayout;
import at.hsol.fountainizer.ui.editorui.settings.PageSetup;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** The page layout of all scripts (spec, 4.14) in the settings file: a template, or own values in mm. */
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
}
