package at.felixb.fountainizer.ui.editorui.text;

import at.felixb.fountainizer.ui.editorui.details.CharacterEdits;
import at.felixb.fountainizer.ui.editorui.parser.dialect.CharacterNotes;
import at.felixb.fountainizer.ui.editorui.parser.dialect.FountainizerBlock;
import at.felixb.fountainizer.ui.editorui.text.ScriptOutline;

import org.apache.commons.text.similarity.DamerauLevenshteinDistance;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Character names that are probably typos of another, more frequent one ("EDWRAD" next to "EDWARD").
 * Two names are similar when the Damerau-Levenshtein distance between them (letters changed, added, left out or
 * swapped with their neighbor) is small for their length. Umlauts count as their spelling out too: KÖNIG and KOENIG
 * are the same name, written two ways. Names that differ in a digit never are similar ("POLIZIST 1",
 * "POLIZIST 2"), and short names only if the rarer is a slip of one or two takes.
 */
public final class CharacterTypos {

    /** Up to this many letters (of the shorter name), one change; more, two. */
    static final int ONE_CHANGE_UP_TO = 7;
    /** Up to this many letters, a name is short: the rarer must have few takes, the other many more. */
    static final int SHORT_UP_TO = 4;
    /** The most takes the rarer of two short names may have. */
    static final int SHORT_MOST_TAKES = 2;
    /** How many times as many takes the more frequent of two short names must have, at least. */
    static final int SHORT_TIMES = 3;

    private static final DamerauLevenshteinDistance DISTANCE = new DamerauLevenshteinDistance(2);
    /** The closest first, then the one with the most takes, then the one first in the script. */
    private static final Comparator<Typo> BEST = Comparator.comparingInt(Typo::distance)
            .thenComparing(typo -> typo.of().takes(), Comparator.reverseOrder())
            .thenComparingInt(typo -> firstLine(typo.of()));

    private CharacterTypos() {
    }

    /** A character that is probably a typo of {@code of}, at {@code distance} changes from it. */
    public record Typo(ScriptOutline.Character of, int distance) {
    }

    /**
     * For every character that is probably a typo, by its {@link ScriptOutline.Character#key()}, the character it
     * is probably a typo of; {@code details} gives what is noted about a character by its name, with the names it
     * is not a typo of.
     */
    public static Map<String, Typo> find(List<ScriptOutline.Character> characters,
                                  Function<String, CharacterNotes> details) {
        return characters.stream()
                .filter(rarer -> rarer.takes() > 0)
                .flatMap(rarer -> best(rarer, characters, details).map(typo -> Map.entry(rarer.key(), typo)).stream())
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    /** What {@code rarer} is most probably a typo of, among {@code characters}; none if of none. */
    private static Optional<Typo> best(ScriptOutline.Character rarer, List<ScriptOutline.Character> characters,
                                      Function<String, CharacterNotes> details) {
        return characters.stream()
                .filter(more -> rarer.takes() < more.takes() && !ignored(rarer, more, details))
                .flatMap(more -> distance(rarer, more).stream().mapToObj(distance -> new Typo(more, distance)))
                .min(BEST);
    }

    /**
     * How many changes make the name of {@code rarer} that of {@code more}, if they are similar; none if not. Takes
     * the rule for short names into account, not whether the pair is ignored.
     */
    static OptionalInt distance(ScriptOutline.Character rarer, ScriptOutline.Character more) {
        String a = compared(rarer.name());
        String b = compared(more.name());
        boolean sameOrNumbered = a.equals(b) || !digits(a).equals(digits(b));
        boolean shortAndNoSlip = Math.min(a.length(), b.length()) <= SHORT_UP_TO
                && (rarer.takes() > SHORT_MOST_TAKES || more.takes() < SHORT_TIMES * rarer.takes());
        if (sameOrNumbered || shortAndNoSlip) {
            return OptionalInt.empty();
        }
        // as written, and with umlauts spelled out: KÖNIG, KOENIG is 0
        return Stream.of(similar(a, b), similar(spelledOut(a), spelledOut(b)))
                .flatMapToInt(OptionalInt::stream)
                .min();
    }

    /** The distance of {@code a} and {@code b} if it is small enough for their length; none if not. */
    private static OptionalInt similar(String a, String b) {
        int allowed = Math.min(a.length(), b.length()) <= ONE_CHANGE_UP_TO ? 1 : 2;
        int distance = DISTANCE.apply(a, b); // -1: more than the threshold of DISTANCE
        return distance >= 0 && distance <= allowed ? OptionalInt.of(distance) : OptionalInt.empty();
    }

    /** Umlauts as they are written without them: Ä as AE, Ö as OE, Ü as UE (ß is SS already in upper case). */
    static String spelledOut(String name) {
        return name.replace("Ä", "AE").replace("Ö", "OE").replace("Ü", "UE");
    }

    /** Whether one of the two is noted as not a typo of the other. */
    private static boolean ignored(ScriptOutline.Character a, ScriptOutline.Character b,
                                   Function<String, CharacterNotes> details) {
        return CharacterEdits.isNotTypoOf(details.apply(a.name()), b.name())
                || CharacterEdits.isNotTypoOf(details.apply(b.name()), a.name());
    }

    /** The name as compared: without {@code @}, upper case. */
    static String compared(String name) {
        String stripped = name.strip();
        return FountainizerBlock.key(stripped.startsWith("@") ? stripped.substring(1) : stripped);
    }

    private static String digits(String name) {
        return name.replaceAll("\\D", "");
    }

    private static int firstLine(ScriptOutline.Character character) {
        return character.takeLines().isEmpty() ? Integer.MAX_VALUE : character.takeLines().get(0);
    }

    /**
     * The names typed into the field "Kein Tippfehler von": separated by commas, spaces around them and empty ones
     * left out.
     */
    public static List<String> typedNames(String typed) {
        return Arrays.stream(typed.split(",")).map(String::strip).filter(name -> !name.isEmpty()).toList();
    }

    /** The names a character is not a typo of, as the field "Kein Tippfehler von" shows them: "MARIA, MARIO". */
    public static String shownNames(List<String> names) {
        return String.join(", ", names);
    }
}
