package at.felixb.fountainizer.parser;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.core.api.types.CharacterPageDetail;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.core.api.types.PageLayout;
import at.felixb.fountainizer.core.api.types.Rgb;
import at.felixb.fountainizer.core.api.types.TextEmphasis;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Fixed options for the JSON printer in the tests: page numbers, takes numbered, a character page with all details,
 * no title page, nothing marked, no page layout.
 */
public class TestOptions implements Options {

    @Override public Set<LineType> numbered() { return EnumSet.of(LineType.CHARACTER); }
    @Override public Set<TextEmphasis> characterStyle() { return EnumSet.noneOf(TextEmphasis.class); }
    @Override public boolean printPageNumber() { return true; }
    @Override public boolean printTitlePage() { return false; }
    @Override public boolean printCharacterPage() { return true; }
    @Override public Map<String, Rgb> highlightedCharacters() { return Map.of(); }
    @Override public String scriptName() { return null; }
    @Override public boolean singleBlankLines() { return false; }
    @Override public PageLayout pageLayout() { return null; }
    @Override public Set<CharacterPageDetail> characterPageDetails() {
        return EnumSet.allOf(CharacterPageDetail.class);
    }
}
