package at.felixb.fountainizer.parser;

import at.felixb.fountainizer.core.api.parser.CharacterInfo;
import at.felixb.fountainizer.core.api.parser.Content;
import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.MetaData;
import at.felixb.fountainizer.core.api.parser.Note;
import at.felixb.fountainizer.core.api.parser.dialect.CharacterEdit;
import at.felixb.fountainizer.core.api.parser.dialect.Dialect;
import at.felixb.fountainizer.core.api.parser.dialect.Numbering;
import at.felixb.fountainizer.core.api.parser.dialect.Session;
import at.felixb.fountainizer.core.api.parser.dialect.TitlePlace;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Reading without a dialect: Fountain as it is. Its sessions change nothing: they place no key of the title page,
 * make no line a transition or a character, change no text, set no number, and give metadata without characters and
 * with every count 0. The parser reads with it when it is built without a dialect.
 */
public final class NoDialect implements Dialect {

    /** The one instance; it holds nothing. */
    public static final NoDialect INSTANCE = new NoDialect();

    private NoDialect() {
    }

    @Override
    public Session start(String text) {
        return QuietSession.INSTANCE;
    }

    /** A session that changes nothing; it holds nothing, so all parses share it. */
    private static final class QuietSession implements Session {

        static final QuietSession INSTANCE = new QuietSession();

        @Override
        public Optional<TitlePlace> titlePlace(String key) {
            return Optional.empty();
        }

        @Override
        public boolean isTransition(Line line) {
            return false;
        }

        @Override
        public boolean isCharacter(Line line) {
            return false;
        }

        @Override
        public void lineRead(Line line, CharacterEdit edit) {
        }

        @Override
        public MetaData bodyRead(Content content, List<? extends Note> notes, Numbering numbering) {
            return EmptyMetaData.INSTANCE;
        }

        @Override
        public void finish(Content content, Numbering numbering) {
        }
    }

    /** Metadata without anything: no characters, no notes, every count 0. */
    private static final class EmptyMetaData implements MetaData {

        static final EmptyMetaData INSTANCE = new EmptyMetaData();

        @Override public int getCharacterLines() { return 0; }
        @Override public int getHeading() { return 0; }
        @Override public int getDialogue() { return 0; }
        @Override public int getParenthetical() { return 0; }
        @Override public int getTransition() { return 0; }
        @Override public int getAction() { return 0; }
        @Override public int getLyrics() { return 0; }
        @Override public int getCentered() { return 0; }
        @Override public int getEmpty() { return 0; }
        @Override public List<? extends CharacterInfo> getCharacters() { return List.of(); }
        @Override public String resolveCharacterAbbreviation(String text) { return null; }
        @Override public List<? extends Note> getNotes() { return List.of(); }
        @Override public Map<String, Integer> getCustomCounts() { return Map.of(); }
        @Override public Map<String, Object> getExtras() { return Map.of(); }
    }
}
