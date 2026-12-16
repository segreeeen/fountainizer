package at.felixb.fountainizer.ui.editorui.parser.dialect;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.core.api.types.CharacterDetails;
import at.felixb.fountainizer.parser.block.FountainizerBlock;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * The characters of one script, as the character lines name them. A line names one speaker or a group
 * ({@code ALICE + BOB}); a speaker can define abbreviations ({@code ROBERT = ROB = R}), by which the lines after it
 * can name it. A character is found by its name in small letters, without emphasis, extension and dual marker.
 */
final class Characters {

    private static final String DEFINITION = "=";
    private static final String GROUP = "\\+";
    /** Bold and italic stars anywhere, underline marks around the name. */
    private static final Pattern EMPHASIS_MARKS = Pattern.compile("\\*+|^_+|_+$");

    /** The characters by name, in the order they first speak. */
    private final Map<String, FountainizerCharacter> byName = new LinkedHashMap<>();
    /** The characters that define an abbreviation, by the abbreviation, in the order they define it. */
    private final Map<String, List<FountainizerCharacter>> byAbbreviation = new HashMap<>();
    /** The character lines so far: the take number of the last one. */
    private int takes;

    /**
     * Counts a character line, as written with its definitions: every speaker of it speaks one take, and all share
     * its take number. A speaker not known yet is added, with the abbreviations it defines.
     *
     * @return the take number of the line
     */
    int speak(String line) {
        int take = ++takes;
        for (String speaker : line.split(GROUP)) {
            String[] parts = found(speaker).split(DEFINITION);
            String fullName = parts[0].trim();
            String known = resolve(fullName);
            FountainizerCharacter character = known == null ? add(fullName, parts, writtenName(speaker))
                    : byName.get(known);
            character.speaks(take);
        }
        return take;
    }

    private FountainizerCharacter add(String fullName, String[] parts, String displayName) {
        FountainizerCharacter character = new FountainizerCharacter(fullName, displayName);
        for (int i = 1; i < parts.length; i++) {
            String abbreviation = parts[i].trim();
            if (!abbreviation.isEmpty() && character.abbreviations().add(abbreviation)) {
                byAbbreviation.computeIfAbsent(abbreviation, key -> new ArrayList<>()).add(character);
            }
        }
        byName.put(fullName, character);
        return character;
    }

    /** The number of character lines so far. */
    int takes() {
        return takes;
    }

    /**
     * The name of the character {@code text} names, by its name or one of its abbreviations; null if none. Of several
     * characters with the same abbreviation, the one that defined it first.
     */
    String resolve(String text) {
        String name = found(text);
        if (byName.containsKey(name)) {
            return name;
        }
        List<FountainizerCharacter> owners = byAbbreviation.get(name);
        return owners == null ? null : owners.getFirst().getName();
    }

    /**
     * A character line as it is printed: the definitions taken out, every speaker as written with its extension, an
     * abbreviation as the full name as first written. {@code ROB + ALICE (O.S.)} gives {@code ROBERT + ALICE (O.S.)}.
     */
    String shown(String line) {
        return Arrays.stream(withoutDefinitions(line).split(GROUP))
                .map(String::trim)
                .map(this::shownSpeaker)
                .collect(Collectors.joining(" + "));
    }

    private String shownSpeaker(String speaker) {
        int parPos = speaker.indexOf('(');
        String name = (parPos > -1 ? speaker.substring(0, parPos) : speaker).trim();
        String extension = parPos > -1 ? " " + speaker.substring(parPos).trim() : "";
        String key = resolve(name);
        if (key != null && !key.equals(found(name))) {
            name = byName.get(key).getDisplayName();
        }
        return name + extension;
    }

    /** Gives every character what the block at the end of the script notes about it, found by its name. */
    void note(Map<String, ? extends CharacterDetails> details) {
        for (FountainizerCharacter character : byName.values()) {
            CharacterDetails noted = details.get(FountainizerBlock.key(character.getDisplayName()));
            if (noted == null) {
                noted = details.get(FountainizerBlock.key(character.getName()));
            }
            if (noted != null) {
                character.setDetails(noted);
            }
        }
    }

    /** The characters by name, or by takes, the most first and the same number by name. */
    List<FountainizerCharacter> sorted(Options.SortMode sort) {
        Comparator<FountainizerCharacter> byNameOrder = Comparator.comparing(FountainizerCharacter::getName);
        Comparator<FountainizerCharacter> order = sort == Options.SortMode.BY_TAKE_COUNT
                ? Comparator.comparingInt(FountainizerCharacter::getTakes).reversed().thenComparing(byNameOrder)
                : byNameOrder;
        return byName.values().stream().sorted(order).toList();
    }

    /** A name without emphasis: {@code **BOB**} and {@code _BOB_} are BOB. */
    static String withoutEmphasis(String name) {
        return EMPHASIS_MARKS.matcher(name.strip()).replaceAll("").strip();
    }

    /** A character line without definitions: {@code ALICE = A + BOB} gives {@code ALICE + BOB}. */
    private static String withoutDefinitions(String line) {
        if (!line.contains(DEFINITION)) {
            return line;
        }
        return Arrays.stream(line.split(GROUP))
                .map(part -> part.split(DEFINITION)[0].trim())
                .collect(Collectors.joining(" + "));
    }

    /** How a name is found: without dual marker, extension and emphasis, in small letters. */
    private static String found(String name) {
        String plain = name.replace("^", "");
        int parPos = plain.indexOf('(');
        if (parPos > -1) {
            plain = plain.substring(0, parPos);
        }
        return withoutEmphasis(plain).toLowerCase(Locale.ROOT);
    }

    /** A speaker as written, without definitions, extension and dual marker: {@code ROBERT = ROB (V.O.)} is ROBERT. */
    private static String writtenName(String speaker) {
        String name = speaker.split(DEFINITION)[0].replace("^", "");
        int parPos = name.indexOf('(');
        return withoutEmphasis(parPos > -1 ? name.substring(0, parPos) : name);
    }
}
