package at.hsol.fountainizer.ui.editorui;

import at.hsol.fountainizer.core.api.types.CharacterDetails;
import at.hsol.fountainizer.core.api.types.CharacterDetailsBlock;
import org.apache.commons.text.similarity.DamerauLevenshteinDistance;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Character names that are probably typos of another, more frequent one ("EDWRAD" next to "EDWARD"; spec, 4.44).
 * Two names are similar when the Damerau-Levenshtein distance between them (letters changed, added, left out or
 * swapped with their neighbor) is small for their length. Umlauts count as their spelling out too: KÖNIG and KOENIG
 * are the same name, written two ways. Names that differ in a digit never are similar ("POLIZIST 1",
 * "POLIZIST 2"), and short names only if the rarer is a slip of one or two takes.
 */
final class CharacterTypos {

    /** Up to this many letters (of the shorter name), one change; more, two. */
    static final int ONE_CHANGE_UP_TO = 7;
    /** Up to this many letters, a name is short: the rarer must have few takes, the other many more. */
    static final int SHORT_UP_TO = 4;
    /** The most takes the rarer of two short names may have. */
    static final int SHORT_MOST_TAKES = 2;
    /** How many times as many takes the more frequent of two short names must have, at least. */
    static final int SHORT_TIMES = 3;

    private static final DamerauLevenshteinDistance DISTANCE = new DamerauLevenshteinDistance(2);

    private CharacterTypos() {
    }

    /** A character that is probably a typo of {@code of}, at {@code distance} changes from it. */
    record Typo(ScriptOutline.Character of, int distance) {
    }

    /**
     * For every character that is probably a typo, by its {@link ScriptOutline.Character#key()}, the character it
     * is probably a typo of; {@code details} gives what is noted about a character by its name, with the names it
     * is not a typo of.
     */
    static Map<String, Typo> find(List<ScriptOutline.Character> characters,
                                  Function<String, CharacterDetails> details) {
        Map<String, Typo> typos = new HashMap<>();
        Comparator<Typo> best = Comparator.comparingInt(Typo::distance)
                .thenComparing(typo -> typo.of().takes(), Comparator.reverseOrder())
                .thenComparingInt(typo -> firstLine(typo.of()));
        for (ScriptOutline.Character rarer : characters) {
            for (ScriptOutline.Character more : characters) {
                if (rarer.takes() == 0 || rarer.takes() >= more.takes()) {
                    continue;
                }
                int distance = distance(rarer, more);
                if (distance < 0 || ignored(rarer, more, details)) {
                    continue;
                }
                Typo typo = new Typo(more, distance);
                typos.merge(rarer.key(), typo, (was, now) -> best.compare(now, was) < 0 ? now : was);
            }
        }
        return typos;
    }

    /**
     * How many changes make the name of {@code rarer} that of {@code more}, if they are similar; -1 if not. Takes
     * the rule for short names into account, not whether the pair is ignored.
     */
    static int distance(ScriptOutline.Character rarer, ScriptOutline.Character more) {
        String a = compared(rarer.name());
        String b = compared(more.name());
        if (a.equals(b) || !digits(a).equals(digits(b))) {
            return -1;
        }
        int shorter = Math.min(a.length(), b.length());
        if (shorter <= SHORT_UP_TO
                && (rarer.takes() > SHORT_MOST_TAKES || more.takes() < SHORT_TIMES * rarer.takes())) {
            return -1;
        }
        int asWritten = similar(a, b);
        int spelledOut = similar(spelledOut(a), spelledOut(b)); // KÖNIG, KOENIG: 0
        if (asWritten < 0) {
            return spelledOut;
        }
        return spelledOut < 0 ? asWritten : Math.min(asWritten, spelledOut);
    }

    /** The distance of {@code a} and {@code b} if it is small enough for their length; -1 if not. */
    private static int similar(String a, String b) {
        int allowed = Math.min(a.length(), b.length()) <= ONE_CHANGE_UP_TO ? 1 : 2;
        int distance = DISTANCE.apply(a, b);
        return distance >= 0 && distance <= allowed ? distance : -1;
    }

    /** Umlauts as they are written without them: Ä as AE, Ö as OE, Ü as UE (ß is SS already in upper case). */
    static String spelledOut(String name) {
        return name.replace("Ä", "AE").replace("Ö", "OE").replace("Ü", "UE");
    }

    /** Whether one of the two is noted as not a typo of the other (spec, 4.44, 6.12). */
    private static boolean ignored(ScriptOutline.Character a, ScriptOutline.Character b,
                                   Function<String, CharacterDetails> details) {
        return details.apply(a.name()).isNotTypoOf(b.name()) || details.apply(b.name()).isNotTypoOf(a.name());
    }

    /** The name as compared: without {@code @}, upper case. */
    static String compared(String name) {
        String stripped = name.strip();
        return CharacterDetailsBlock.key(stripped.startsWith("@") ? stripped.substring(1) : stripped);
    }

    private static String digits(String name) {
        return name.replaceAll("\\D", "");
    }

    private static int firstLine(ScriptOutline.Character character) {
        return character.takeLines().isEmpty() ? Integer.MAX_VALUE : character.takeLines().get(0);
    }
}
