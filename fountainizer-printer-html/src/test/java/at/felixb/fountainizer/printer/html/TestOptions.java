package at.felixb.fountainizer.printer.html;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.core.api.types.CharacterPageDetail;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.core.api.types.PageLayout;
import at.felixb.fountainizer.core.api.types.Rgb;
import at.felixb.fountainizer.core.api.types.TextEmphasis;

import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Options for the tests, each one set as a test needs it. Unless set: page numbers, takes numbered, characters by
 * name, a character page with all details, no title page, nothing marked, the standard page layout.
 */
public class TestOptions implements Options {

    private Set<LineType> numbered = EnumSet.of(LineType.CHARACTER);
    private Set<TextEmphasis> characterStyle = EnumSet.noneOf(TextEmphasis.class);
    private boolean printPageNumber = true;
    private boolean printTitlePage;
    private boolean singleBlankLines;
    private boolean printCharacterPage = true;
    private Map<String, Rgb> highlightedCharacters = new LinkedHashMap<>();
    private String scriptName;
    private PageLayout pageLayout = TestPageLayout.standard();
    private Set<CharacterPageDetail> characterPageDetails = EnumSet.allOf(CharacterPageDetail.class);

    @Override public Set<LineType> numbered() { return copy(numbered, LineType.class); }
    @Override public Set<TextEmphasis> characterStyle() { return copy(characterStyle, TextEmphasis.class); }
    @Override public boolean printPageNumber() { return printPageNumber; }
    @Override public boolean printTitlePage() { return printTitlePage; }
    @Override public boolean printCharacterPage() { return printCharacterPage; }
    @Override public Map<String,
            Rgb> highlightedCharacters() { return Collections.unmodifiableMap(highlightedCharacters); }
    @Override public String scriptName() { return scriptName; }
    @Override public PageLayout pageLayout() { return pageLayout; }
    @Override public Set<CharacterPageDetail> characterPageDetails() { return copy(characterPageDetails,
            CharacterPageDetail.class); }

    /** Numbers the takes or not; the other kinds in {@link #numbered()} stay as they are. */
    public void setPrintTakeNumbers(boolean takes) {
        Set<LineType> changed = copy(numbered, LineType.class);
        if (takes) {
            changed.add(LineType.CHARACTER);
        } else {
            changed.remove(LineType.CHARACTER);
        }
        numbered = changed;
    }

    public void setNumbered(Set<LineType> numbered) { this.numbered = copy(numbered, LineType.class); }
    public void setCharacterStyle(Set<TextEmphasis> characterStyle) { this.characterStyle = copy(characterStyle,
            TextEmphasis.class); }
    public void setPrintPageNumbers(boolean printPageNumber) { this.printPageNumber = printPageNumber; }
    public void setPrintTitlePage(boolean printTitlePage) { this.printTitlePage = printTitlePage; }
    public void setPrintCharacterPage(boolean printCharacterPage) { this.printCharacterPage = printCharacterPage; }
    public void setHighlightedCharacters(Map<String,
            Rgb> characters) { this.highlightedCharacters = new LinkedHashMap<>(characters); }
    public void setScriptName(String scriptName) { this.scriptName = scriptName; }
    public void setSingleBlankLines(boolean singleBlankLines) { this.singleBlankLines = singleBlankLines; }
    public void setPageLayout(PageLayout pageLayout) { this.pageLayout = pageLayout; }
    public void setCharacterPageDetails(Set<CharacterPageDetail> details) { this.characterPageDetails = copy(details,
            CharacterPageDetail.class); }

    /** A copy of {@code values} in the order of their enum. */
    private static <E extends Enum<E>> EnumSet<E> copy(Set<E> values, Class<E> type) {
        EnumSet<E> copy = EnumSet.noneOf(type);
        copy.addAll(values);
        return copy;
    }

    @Override
    public boolean singleBlankLines() {
        return singleBlankLines;
    }
}
