package at.hsol.fountainizer.core.api.types;

import at.hsol.fountainizer.core.api.parser.CharacterInfo;

import java.util.Locale;

/**
 * What the character page prints of a character besides its name and takes (spec, 6.9), if noted
 * ({@link CharacterDetails}). Which ones is an option of the print, {@code Options#characterPageDetails()}.
 */
public enum CharacterPageDetail {

    GENDER("Gender", "Geschlecht"),
    TRAITS("Traits", "Eigenschaften"),
    BACKGROUND("Background", "Hintergrund");

    private final String english;
    private final String german;

    CharacterPageDetail(String english, String german) {
        this.english = english;
        this.german = german;
    }

    /** The name of the detail as printed, in German or English. */
    public String label(boolean inGerman) {
        return inGerman ? german : english;
    }

    /** Whether any of {@code characters} has one of {@code details} noted: then the character page is spaced. */
    public static boolean anyNoted(java.util.Collection<? extends CharacterInfo> characters,
                                   java.util.Set<CharacterPageDetail> details) {
        return characters.stream().anyMatch(character -> details.stream()
                .anyMatch(detail -> !detail.of(character, false).isBlank()));
    }

    /** What is noted of this detail for {@code character}, as printed; empty if nothing. */
    public String of(CharacterInfo character, boolean inGerman) {
        return switch (this) {
            case GENDER -> genderText(character.getGenderText(), inGerman);
            case TRAITS -> character.getTraits();
            case BACKGROUND -> character.getBackground();
        };
    }

    /** Whether the print is in German: the language of the system (spec, 6.9). */
    public static boolean german() {
        return Locale.getDefault().getLanguage().equals(Locale.GERMAN.getLanguage());
    }

    /**
     * A gender as noted ({@link CharacterDetails#MALE} …) as printed: "male" in German is "männlich"; own words as
     * they are.
     */
    public static String genderText(String gender, boolean inGerman) {
        if (!inGerman) {
            return gender;
        }
        return switch (gender) {
            case CharacterDetails.MALE -> "männlich";
            case CharacterDetails.FEMALE -> "weiblich";
            case CharacterDetails.DIVERSE -> "divers";
            case CharacterDetails.UNKNOWN -> "unbekannt";
            default -> gender;
        };
    }
}
