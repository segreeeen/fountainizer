package at.felixb.fountainizer.printer.pdf.pager;

import at.felixb.fountainizer.core.api.parser.CharacterInfo;
import at.felixb.fountainizer.core.api.types.CharacterPageDetail;

import java.util.Collection;
import java.util.Locale;
import java.util.Set;

/** The texts of the character page: the names of the details and what is noted of them, in German or English. */
final class CharacterPageText {

    private CharacterPageText() {
    }

    /** Whether the print is in German: the language of the system. */
    static boolean german() {
        return Locale.getDefault().getLanguage().equals(Locale.GERMAN.getLanguage());
    }

    /** The name of {@code detail} as printed, in German or English. */
    static String label(CharacterPageDetail detail, boolean inGerman) {
        return switch (detail) {
            case GENDER -> inGerman ? "Geschlecht" : "Gender";
            case TRAITS -> inGerman ? "Eigenschaften" : "Traits";
            case BACKGROUND -> inGerman ? "Hintergrund" : "Background";
        };
    }

    /** What is noted of {@code detail} for {@code character}, as printed; empty if nothing. */
    static String value(CharacterPageDetail detail, CharacterInfo character, boolean inGerman) {
        return switch (detail) {
            case GENDER -> genderText(character.getGenderText(), inGerman);
            case TRAITS -> character.getTraits();
            case BACKGROUND -> character.getBackground();
        };
    }

    /** Whether any of {@code characters} has one of {@code details} noted: then the character page is spaced. */
    static boolean anyNoted(Collection<? extends CharacterInfo> characters, Set<CharacterPageDetail> details) {
        return characters.stream().anyMatch(character -> details.stream()
                .anyMatch(detail -> !value(detail, character, false).isBlank()));
    }

    /** A gender as noted in the script, as printed: "male" in German is "männlich"; own words stay as they are. */
    private static String genderText(String gender, boolean inGerman) {
        if (!inGerman) {
            return gender;
        }
        return switch (gender) {
            case "male" -> "männlich";
            case "female" -> "weiblich";
            case "diverse" -> "divers";
            case "unknown" -> "unbekannt";
            default -> gender;
        };
    }
}
