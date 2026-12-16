package at.felixb.fountainizer.ui.simplegui;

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
 * What the simple window hands to parser and printers ({@link GuiSettings#toOptions()}): names over dialogues as they
 * are, a character page with all details, the {@link StandardPage}, no name for header and footer.
 *
 * @param numbered            {@link LineType#CHARACTER} if the takes are numbered, else nothing
 * @param highlightedCharacters the one character marked, or none
 */
record SimpleOptions(boolean printTitlePage, boolean printCharacterPage, SortMode sortCharacters,
                     Set<LineType> numbered, boolean printPageNumber, Map<String, Rgb> highlightedCharacters)
        implements Options {

    private static final PageLayout PAGE = new StandardPage();

    SimpleOptions {
        numbered = Set.copyOf(numbered);
        highlightedCharacters = Map.copyOf(highlightedCharacters);
    }

    @Override
    public Set<TextEmphasis> characterStyle() {
        return Set.of();
    }

    @Override
    public String scriptName() {
        return null;
    }

    @Override
    public PageLayout pageLayout() {
        return PAGE;
    }

    @Override
    public Set<CharacterPageDetail> characterPageDetails() {
        return EnumSet.allOf(CharacterPageDetail.class);
    }
}
