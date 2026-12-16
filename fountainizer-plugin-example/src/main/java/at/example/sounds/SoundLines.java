package at.example.sounds;

import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.extension.CustomLineType;
import at.felixb.fountainizer.core.api.parser.extension.LineContext;
import at.felixb.fountainizer.core.api.parser.extension.LineRule;
import at.felixb.fountainizer.core.api.parser.extension.Match;
import at.felixb.fountainizer.core.api.parser.extension.ParserExtension;
import at.felixb.fountainizer.core.api.parser.extension.TitlePageField;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.core.api.types.PageLayout;
import at.felixb.fountainizer.plugin.component.Color;
import at.felixb.fountainizer.plugin.parsing.LineTypeBuilder;
import at.felixb.fountainizer.plugin.parsing.Parsing;

import java.util.Map;
import java.util.Optional;

/**
 * What the parser learns from this plugin: lines of sounds ({@code GERÄUSCH: Tür knarrt}) and of music
 * ({@code MUSIK: leise Klaviermusik}), and the key {@code Sprecher} on the title page.
 * <p>
 * The prefixes can be changed in the settings; the line types stay the same, so the list of sounds and the marker
 * do not need to know the prefixes. Everything here is immutable and can be used on any thread, as the parser runs
 * in the background.
 *
 * @param soundPrefix the prefix of a line of sound, such as {@code GERÄUSCH:}
 * @param musicPrefix the prefix of a line of music, such as {@code MUSIK:}
 */
record SoundLines(String soundPrefix, String musicPrefix) {

    static final String DEFAULT_SOUND_PREFIX = "GERÄUSCH:";
    static final String DEFAULT_MUSIC_PREFIX = "MUSIK:";

    /** The id of the line type of sounds; the ids of line types start with the plugin's id. */
    static final String SOUND_ID = "at.example.sounds.sound";
    /** The id of the line type of music. */
    static final String MUSIC_ID = "at.example.sounds.music";

    /** How the editor shows the lines: in colors of the palette, so they fit every palette. */
    static final Map<String, Color> COLORS = Map.of(SOUND_ID, Color.TRANSITION, MUSIC_ID, Color.CHARACTER);

    /** A key of the title page for the speakers, printed centered under the title. */
    static final String SPEAKERS_KEY = "Sprecher";

    /**
     * The prefixes, each stripped of spaces at its ends; an empty one stands for its default.
     */
    SoundLines {
        soundPrefix = soundPrefix == null || soundPrefix.isBlank() ? DEFAULT_SOUND_PREFIX : soundPrefix.strip();
        musicPrefix = musicPrefix == null || musicPrefix.isBlank() ? DEFAULT_MUSIC_PREFIX : musicPrefix.strip();
    }

    static SoundLines defaults() {
        return new SoundLines(DEFAULT_SOUND_PREFIX, DEFAULT_MUSIC_PREFIX);
    }

    /**
     * The parser extension with these prefixes, built with the editor's builders; the plugin registers a new one when
     * the prefixes change.
     */
    ParserExtension extension(Parsing parsing) {
        CustomLineType sound = indented(parsing.lineType(SOUND_ID, "Geräusch"));
        CustomLineType music = indented(parsing.lineType(MUSIC_ID, "Musik"));
        return parsing.extension("at.example.sounds")
                .lineType(sound)
                .lineType(music)
                // asked before the built-in types: "MUSIK:" alone would else be taken for a transition
                .lineRule(LineRule.Place.BEFORE_BUILTIN, line -> test(line, sound, music))
                .titlePageField(SPEAKERS_KEY, TitlePageField.Place.CENTERED)
                .build();
    }

    /** Indented like a parenthetical and printed in italics, without the prefix. */
    private static CustomLineType indented(LineTypeBuilder type) {
        return type.spacing(108, 0, 12, 0, PageLayout.Alignment.LEFT).italic().build();
    }

    /**
     * Whether {@code line} is a sound or music: it starts with one of the prefixes. The prefix is the line's marker,
     * so the parser leaves it out of the line's text and does not print it.
     */
    Optional<Match> test(LineContext line, CustomLineType sound, CustomLineType music) {
        String text = line.text();
        if (text.startsWith(soundPrefix)) {
            return Optional.of(line.match(sound, soundPrefix.length()));
        }
        if (text.startsWith(musicPrefix)) {
            return Optional.of(line.match(music, musicPrefix.length()));
        }
        return Optional.empty();
    }

    /** Whether {@code line}, as the parser understood it, is a sound. */
    static boolean isSound(Line line) {
        return isOfType(line, SOUND_ID);
    }

    /** Whether {@code line}, as the parser understood it, is music. */
    static boolean isMusic(Line line) {
        return isOfType(line, MUSIC_ID);
    }

    private static boolean isOfType(Line line, String typeId) {
        return line.getLineType() == LineType.CUSTOM
                && line.getCustomType().map(CustomLineType::id).filter(typeId::equals).isPresent();
    }
}
