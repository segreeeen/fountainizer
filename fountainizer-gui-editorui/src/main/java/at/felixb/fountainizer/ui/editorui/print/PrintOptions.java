package at.felixb.fountainizer.ui.editorui.print;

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
import java.util.Objects;
import java.util.Set;

/**
 * What the editor hands to parser and printers: the options of a script ({@link ScriptOptions#toOptions()}) with the
 * page layout of the settings and the name of the script. The sets keep the order of their enums, the marked
 * characters the order they were chosen in.
 */
public record PrintOptions(Set<LineType> numbered, Set<TextEmphasis> characterStyle, boolean printPageNumber,
                           SortMode sortCharacters, boolean printTitlePage, boolean printCharacterPage,
                           Map<String, Rgb> highlightedCharacters, String scriptName, PageLayout pageLayout,
                           Set<CharacterPageDetail> characterPageDetails) implements Options {

    public PrintOptions {
        numbered = Collections.unmodifiableSet(copy(numbered, LineType.class));
        characterStyle = Collections.unmodifiableSet(copy(characterStyle, TextEmphasis.class));
        Objects.requireNonNull(sortCharacters);
        highlightedCharacters = Collections.unmodifiableMap(new LinkedHashMap<>(highlightedCharacters));
        Objects.requireNonNull(pageLayout);
        characterPageDetails = Collections.unmodifiableSet(copy(characterPageDetails, CharacterPageDetail.class));
    }

    /** These options for the script named {@code newScriptName}; null for none. */
    public PrintOptions withScriptName(String newScriptName) {
        return new PrintOptions(numbered, characterStyle, printPageNumber, sortCharacters, printTitlePage,
                printCharacterPage, highlightedCharacters, newScriptName, pageLayout, characterPageDetails);
    }

    /** Whether the takes are numbered. */
    public boolean printTakeNumber() {
        return numbered.contains(LineType.CHARACTER);
    }

    private static <E extends Enum<E>> EnumSet<E> copy(Set<E> values, Class<E> type) {
        EnumSet<E> copy = EnumSet.noneOf(type);
        copy.addAll(values);
        return copy;
    }
}
