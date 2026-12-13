package at.example.sounds;

import at.felixb.fountainizer.core.api.parser.extension.LineContext;
import at.felixb.fountainizer.core.api.parser.extension.Match;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests of the plugin's own logic, with the plugin API only, as a plugin author writes them. Whether the editor
 * uses the plugin as intended is tested in the editor's repository, with the built JAR.
 */
class SoundLinesTest {

    private static Optional<Match> test(SoundLines lines, String text) {
        return lines.test(new LineContext(text, Optional.empty(), "", "", true, true));
    }

    @Test
    void linesWithAPrefixAreSoundsOrMusic() {
        SoundLines lines = SoundLines.defaults();
        assertEquals(Optional.of(Match.of(SoundLines.SOUND, 9)), test(lines, "GERÄUSCH: Tür knarrt"));
        assertEquals(Optional.of(Match.of(SoundLines.MUSIC, 6)), test(lines, "MUSIK: leise Klaviermusik"));
        assertEquals(Optional.empty(), test(lines, "Die Tür knarrt."));
        assertEquals(Optional.empty(), test(lines, "geräusch: klein geschrieben"));
    }

    @Test
    void thePrefixesComeFromTheSettings() {
        SoundLines lines = new SoundLines("  SFX: ", "");
        assertEquals("SFX:", lines.soundPrefix());
        assertEquals(SoundLines.DEFAULT_MUSIC_PREFIX, lines.musicPrefix(), "an empty one stands for its default");
        assertEquals(Optional.of(Match.of(SoundLines.SOUND, 4)), test(lines, "SFX: Donner"));
        assertEquals(Optional.empty(), test(lines, "GERÄUSCH: Donner"));
    }

    @Test
    void aSoundIsInsertedAfterTheLineOfTheCursor() {
        String text = "INT. KÜCHE – NACHT\n\nAnna öffnet die Tür.";
        InsertSound.Insertion insertion = InsertSound.insertion(text, 25, "GERÄUSCH:");
        assertEquals(text.length(), insertion.position());
        assertEquals("\nGERÄUSCH: ", insertion.text());
        assertEquals(text.length() + 11, insertion.cursor());
    }

    @Test
    void onAnEmptyLineTheSoundGoesIntoIt() {
        String text = "INT. KÜCHE – NACHT\n\nAnna öffnet die Tür.";
        InsertSound.Insertion insertion = InsertSound.insertion(text, 19, "GERÄUSCH:");
        assertEquals(new InsertSound.Insertion(19, "GERÄUSCH: ", 29), insertion);
    }

    @Test
    void theMarkerFindsTheLines() {
        String text = "eins\nGERÄUSCH:  \ndrei";
        assertEquals(java.util.List.of(0, 5, 17), EmptySounds.lineStarts(text));
        assertEquals(14, EmptySounds.lineEnd(text, 5), "without the spaces at the end");
    }
}
