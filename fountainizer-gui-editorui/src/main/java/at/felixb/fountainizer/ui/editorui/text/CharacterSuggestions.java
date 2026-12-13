package at.felixb.fountainizer.ui.editorui.text;

import at.felixb.fountainizer.core.api.parser.CharacterInfo;
import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.MetaData;
import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.ui.editorui.text.TypedName;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

/**
 * Which character names to suggest at a line, best first.
 * <ul>
 *   <li>All characters of the script, as written in it ({@link CharacterInfo#getDisplayName()}); abbreviations are
 *   not suggested. Only names that start with the typed prefix (any case), not the prefix itself.</li>
 *   <li>Not the previous speaker: the characters of the last character line before the cursor are left out,
 *   because a character rarely answers itself. Neither the other speakers of a group line that is being
 *   written.</li>
 *   <li>First the character that spoke before the previous speaker: in a dialogue of JIM and ANNA, ANNA comes
 *   first after JIM. Then by number of takes (most first), then alphabetically.</li>
 * </ul>
 */
public final class CharacterSuggestions {

    private CharacterSuggestions() {
    }

    /**
     * @param script     the parsed script
     * @param cursorLine the line of the cursor, counted from 0 like {@link Line#getLineNr()}
     * @param typed      the name being typed
     */
    public static List<String> suggest(ParserResult script, int cursorLine, TypedName typed) {
        MetaData metaData = script.metaData();
        List<Set<String>> speakersBefore = speakersBefore(script, cursorLine);
        Set<String> previousSpeakers = speakersBefore.isEmpty() ? Set.of() : speakersBefore.get(0);
        List<String> spokeBefore = spokeBeforePrevious(speakersBefore, previousSpeakers);
        Set<String> notSuggested = new HashSet<>(previousSpeakers);
        notSuggested.addAll(resolve(typed.otherSpeakers(), metaData));
        String prefix = typed.prefix();

        Comparator<CharacterInfo> bestFirst = Comparator
                .comparingInt((CharacterInfo character) -> rank(spokeBefore, character))
                .thenComparing(Comparator.comparingInt(CharacterInfo::getTakes).reversed())
                .thenComparing(CharacterInfo::getDisplayName, String.CASE_INSENSITIVE_ORDER);
        return metaData.getCharacters().stream()
                .filter(character -> !notSuggested.contains(character.getName()))
                .filter(character -> startsWithIgnoringCase(character.getDisplayName(), prefix))
                .filter(character -> !character.getDisplayName().equalsIgnoreCase(prefix))
                .sorted(bestFirst)
                .map(CharacterInfo::getDisplayName)
                .toList();
    }

    /** The speakers of every character line before the cursor line, the nearest first. */
    private static List<Set<String>> speakersBefore(ParserResult script, int cursorLine) {
        List<Set<String>> speakers = new ArrayList<>(StreamSupport.stream(script.content().spliterator(), false)
                .takeWhile(line -> line.getLineNr() < cursorLine)
                .filter(line -> line.getLineType() == LineType.CHARACTER)
                .map(line -> speakers(line, script.metaData()))
                .toList());
        Collections.reverse(speakers); // the nearest first
        return speakers;
    }

    /** The characters of a character line ({@link CharacterInfo#getName()}), several for a group line. */
    private static Set<String> speakers(Line characterLine, MetaData metaData) {
        return resolve(List.of(characterLine.getText().split("\\+")), metaData);
    }

    /** The characters ({@link CharacterInfo#getName()}) of names as written; unknown names are left out. */
    private static Set<String> resolve(List<String> writtenNames, MetaData metaData) {
        return writtenNames.stream()
                .map(metaData::resolveCharacterAbbreviation) // also drops the extension
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    /** The characters of the nearest character line before the previous one that has someone else speaking. */
    private static List<String> spokeBeforePrevious(List<Set<String>> speakersBefore, Set<String> previousSpeakers) {
        return speakersBefore.stream()
                .map(speakers -> speakers.stream().filter(speaker -> !previousSpeakers.contains(speaker)).toList())
                .filter(others -> !others.isEmpty())
                .findFirst().orElse(List.of());
    }

    /** The position in {@code spokeBefore}, or after all of them. */
    private static int rank(List<String> spokeBefore, CharacterInfo character) {
        int index = spokeBefore.indexOf(character.getName());
        return index >= 0 ? index : spokeBefore.size();
    }

    private static boolean startsWithIgnoringCase(String name, String prefix) {
        return name.regionMatches(true, 0, Objects.requireNonNull(prefix), 0, prefix.length());
    }
}
