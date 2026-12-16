package at.felixb.fountainizer.parser;

import at.felixb.fountainizer.core.api.parser.CharacterInfo;
import at.felixb.fountainizer.core.api.parser.MetaData;
import at.felixb.fountainizer.core.api.parser.Note;

import java.util.List;
import java.util.Map;

/**
 * The metadata of a dialect, with what parser extensions put into the result: everything comes from the dialect,
 * the extras from the parser.
 */
final class DialectMetaData implements MetaData {

    private final MetaData dialect;
    private final ParserMetaData parser;

    DialectMetaData(MetaData dialect, ParserMetaData parser) {
        this.dialect = dialect;
        this.parser = parser;
    }

    @Override public int getCharacterLines() { return dialect.getCharacterLines(); }
    @Override public int getHeading() { return dialect.getHeading(); }
    @Override public int getDialogue() { return dialect.getDialogue(); }
    @Override public int getParenthetical() { return dialect.getParenthetical(); }
    @Override public int getTransition() { return dialect.getTransition(); }
    @Override public int getAction() { return dialect.getAction(); }
    @Override public int getLyrics() { return dialect.getLyrics(); }
    @Override public int getCentered() { return dialect.getCentered(); }
    @Override public int getEmpty() { return dialect.getEmpty(); }
    @Override public List<? extends CharacterInfo> getCharacters() { return dialect.getCharacters(); }
    @Override public String resolveCharacterAbbreviation(String text) {
        return dialect.resolveCharacterAbbreviation(text);
    }
    @Override public List<? extends Note> getNotes() { return dialect.getNotes(); }
    @Override public Map<String, Integer> getCustomCounts() { return dialect.getCustomCounts(); }
    @Override public Map<String, Object> getExtras() { return parser.getExtras(); }
}
