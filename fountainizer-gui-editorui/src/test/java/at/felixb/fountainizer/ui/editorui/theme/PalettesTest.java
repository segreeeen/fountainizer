package at.felixb.fountainizer.ui.editorui.theme;

import at.felixb.fountainizer.ui.editorui.settings.SettingsFile;
import at.felixb.fountainizer.ui.editorui.theme.Palette;
import at.felixb.fountainizer.ui.editorui.theme.PaletteRole;
import at.felixb.fountainizer.ui.editorui.theme.Palettes;
import javafx.scene.paint.Color;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The palettes of the editor: built-in ones, own ones in files, the choice in the settings. */
class PalettesTest {

    /** WCAG contrast that text must have on its background to be read without effort, for large text. */
    private static final double READABLE = 3.0;

    @TempDir
    Path directory;

    @Test
    void builtInPalettesAreTheOnesOfTheSpecPaperFirst() {
        List<String> ids = Palettes.builtIn().stream().map(Palette::id).toList();
        assertEquals(List.of("paper", "solarized-light", "github-light", "catppuccin-latte", "one-dark",
                "solarized-dark", "dracula", "catppuccin-mocha", "nord", "gruvbox-dark", "tokyo-night"), ids);
        assertEquals(Palettes.DEFAULT, ids.getFirst());
        assertEquals("Nord", Palettes.builtIn("nord").orElseThrow().name());
        for (Palette palette : Palettes.builtIn()) {
            assertTrue(palette.builtIn());
            assertEquals(palette.id().matches("paper|.*-light|.*-latte"), !palette.isDark(), palette.id());
        }
    }

    @Test
    void scriptTextIsReadableInEveryBuiltInPalette() {
        for (Palette palette : Palettes.builtIn()) {
            Color background = palette.color(PaletteRole.EDITOR_BACKGROUND);
            for (PaletteRole role : List.of(PaletteRole.EDITOR_TEXT, PaletteRole.HEADING, PaletteRole.CHARACTER,
                    PaletteRole.DIALOGUE, PaletteRole.ACTION, PaletteRole.TRANSITION)) {
                assertTrue(contrast(palette.color(role), background) >= READABLE, palette.id() + " " + role);
            }
            assertTrue(contrast(palette.color(PaletteRole.DIALOGUE), palette.color(PaletteRole.SELECTION))
                    >= READABLE, palette.id() + " selection");
            assertTrue(contrast(palette.color(PaletteRole.UI_TEXT), palette.color(PaletteRole.WINDOW_BACKGROUND))
                    >= READABLE, palette.id() + " interface");
            // the default button (OK) and the selection in lists have the accent color
            Color accent = palette.color(PaletteRole.ACCENT);
            assertTrue(Palette.contrast(palette.textOnAccent(), accent) >= 4.5, palette.id() + " accent");
        }
    }

    @Test
    void theHintInATextFieldIsReadableAndLighterThanTypedTextInEveryBuiltInPalette() {
        for (Palette palette : Palettes.builtIn()) {
            Color field = palette.color(PaletteRole.EDITOR_BACKGROUND);
            Color hint = palette.promptText();
            double typed = Math.max(Palette.contrast(palette.lightText(), field),
                    Palette.contrast(palette.darkText(), field));
            assertTrue(Palette.contrast(hint, field) >= 4.5, palette.id());
            assertTrue(Palette.contrast(hint, field) < typed, palette.id() + ": lighter than typed text");
            assertTrue(palette.css().contains("-fx-prompt-text-fill: " + Palette.hex(hint)), palette.id());
        }
    }

    @Test
    void stylesheetHasEveryRoleAndTheControlColors() {
        String css = Palettes.builtIn("nord").orElseThrow().css();
        for (PaletteRole role : PaletteRole.values()) {
            assertTrue(css.contains(role.cssName() + ": #"), role.cssName());
        }
        assertTrue(css.contains("-fe-heading: #88c0d0;"));
        assertTrue(css.contains("-fx-background: #3b4252;"));
        assertTrue(css.contains("-fe-preview-background: #"));
        assertTrue(css.contains("-fx-light-text-color: #e5e9f0;")); // dark: light text on the controls
        assertTrue(css.contains("-fx-mid-text-color: #333333;")); // … but dark on the brightest ones
        assertTrue(css.contains("-fx-default-button: #88c0d0;"));
        assertTrue(css.contains(".button:default {\n    -fx-text-fill: #2e3440;")); // Nord's dark on its blue
        assertTrue(Palettes.builtIn("paper").orElseThrow().css().contains("-fx-dark-text-color: #1f1f1f;"));
    }

    @Test
    void hexColorsAreReadWithOrWithoutHash() {
        assertEquals(Optional.of(Color.web("#1f4e8c")), Palette.parseHex(" #1F4E8C "));
        assertEquals(Optional.of(Color.web("#1f4e8c")), Palette.parseHex("1f4e8c"));
        assertEquals(Optional.empty(), Palette.parseHex("#1f4e8"));
        assertEquals(Optional.empty(), Palette.parseHex("red"));
        assertEquals("#1f4e8c", Palette.hex(Color.web("#1F4E8C")));
    }

    @Test
    void ownPalettesAreSavedReadAndDeleted() {
        Palettes store = new Palettes(directory.resolve("palettes"));
        Palette own = Palettes.builtIn("nord").orElseThrow().copy(Palettes.newId(), "Mein Nord")
                .with(PaletteRole.HEADING, Color.web("#ff0000"));
        store.save(own);
        Palette other = Palettes.builtIn("paper").orElseThrow().copy(Palettes.newId(), "anders");
        store.save(other);

        List<Palette> read = store.custom();
        assertEquals(List.of(other, own), read); // by name, case ignored
        assertEquals("nord", read.get(1).template());
        assertFalse(read.get(1).builtIn());

        store.delete(own.id());
        assertEquals(List.of(other), store.custom());
    }

    @Test
    void missingColorsComeFromTheTemplateAndBrokenFilesAreLeftOut() throws IOException {
        Path folder = Files.createDirectories(directory.resolve("palettes"));
        Files.writeString(folder.resolve("custom-1.properties"), "name=Halb\ntemplate=dracula\nheading=#123456\n"
                + "dialogue=kein Hex\n");
        Files.writeString(folder.resolve("custom-2.properties"), "name=\\u12"); // not readable
        Files.writeString(folder.resolve("notes.properties"), "name=keine Palette\n");

        List<Palette> read = new Palettes(folder).custom();
        assertEquals(1, read.size());
        Palette half = read.getFirst();
        assertEquals("Halb", half.name());
        assertEquals(Color.web("#123456"), half.color(PaletteRole.HEADING));
        assertEquals(Palettes.builtIn("dracula").orElseThrow().color(PaletteRole.DIALOGUE), half.color(PaletteRole.DIALOGUE));
    }

    @Test
    void builtInPalettesAndForeignIdsAreNotWritten() {
        Palettes store = new Palettes(directory);
        assertThrows(IllegalArgumentException.class, () -> store.save(Palettes.builtIn("nord").orElseThrow()));
        assertThrows(IllegalArgumentException.class, () -> store.delete("custom-../settings"));
        assertThrows(IllegalArgumentException.class, () -> store.delete("nord"));
    }

    @Test
    void theChoiceIsInTheSettingsAndFallsBackToPaper() throws IOException {
        Path settings = directory.resolve("settings.properties");
        Files.writeString(settings, "backup.autosave=true\n");
        List<Palette> all = new ArrayList<>(Palettes.builtIn());
        assertEquals("paper", Palettes.selected(settings, all).id());

        Palettes.select(settings, "tokyo-night");
        assertEquals("tokyo-night", Palettes.selected(settings, all).id());
        assertEquals("true", SettingsFile.read(settings).getProperty("backup.autosave")); // kept

        Palettes.select(settings, "custom-gone");
        assertEquals("paper", Palettes.selected(settings, all).id());
    }

    @Test
    void aCopyKeepsTheTemplateOfItsBuiltInPalette() {
        Palette copy = Palettes.builtIn("gruvbox-dark").orElseThrow().copy("custom-a", "A");
        Palette copyOfCopy = copy.copy("custom-b", "B");
        assertEquals("gruvbox-dark", copy.template());
        assertEquals("gruvbox-dark", copyOfCopy.template());
        Palette changed = copy.with(PaletteRole.ACCENT, Color.WHITE);
        assertEquals(Palettes.builtIn("gruvbox-dark").orElseThrow().colors(),
                changed.withColorsOf(Palettes.builtIn("gruvbox-dark").orElseThrow()).colors());
    }

    private static double contrast(Color a, Color b) {
        return Palette.contrast(a, b);
    }
}
