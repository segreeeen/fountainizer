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

    /**
     * Indented like a parenthetical and printed in italics, without the prefix. The ids of line types start with the
     * plugin's id, so they cannot clash with those of other plugins.
     */
    private static final PageLayout.Spacing INDENTED = new PageLayout.Spacing(108, 0, 12, 0,
            PageLayout.Alignment.LEFT);
    static final CustomLineType SOUND = CustomLineType.builder("at.example.sounds.sound", "Geräusch")
            .spacing(INDENTED)
            .italic()
            .build();
    static final CustomLineType MUSIC = CustomLineType.builder("at.example.sounds.music", "Musik")
            .spacing(INDENTED)
            .italic()
            .build();

    /** How the editor shows the lines: in colors of the palette, so they fit every palette. */
    static final Map<String, Color> COLORS = Map.of(SOUND.id(), Color.TRANSITION, MUSIC.id(), Color.CHARACTER);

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

    /** The parser extension with these prefixes; the plugin registers a new one when the prefixes change. */
    ParserExtension extension() {
        return ParserExtension.builder("at.example.sounds")
                .lineType(SOUND)
                .lineType(MUSIC)
                // asked before the built-in types: "MUSIK:" alone would else be taken for a transition
                .lineRule(LineRule.Place.BEFORE_BUILTIN, this::test)
                .titlePageField(SPEAKERS_KEY, TitlePageField.Place.CENTERED)
                .build();
    }

    /**
     * Whether {@code line} is a sound or music: it starts with one of the prefixes. The prefix is the line's marker,
     * so the parser leaves it out of the line's text and does not print it.
     */
    Optional<Match> test(LineContext line) {
        String text = line.text();
        if (text.startsWith(soundPrefix)) {
            return Optional.of(Match.of(SOUND, soundPrefix.length()));
        }
        if (text.startsWith(musicPrefix)) {
            return Optional.of(Match.of(MUSIC, musicPrefix.length()));
        }
        return Optional.empty();
    }

    /** Whether {@code line}, as the parser understood it, is a sound. */
    static boolean isSound(Line line) {
        return isOfType(line, SOUND);
    }

    /** Whether {@code line}, as the parser understood it, is music. */
    static boolean isMusic(Line line) {
        return isOfType(line, MUSIC);
    }

    private static boolean isOfType(Line line, CustomLineType type) {
        return line.getLineType() == LineType.CUSTOM && line.getCustomType().filter(type::equals).isPresent();
    }
}
