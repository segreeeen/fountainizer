package at.felixb.fountainizer.ui.editorui.details;

import at.felixb.fountainizer.ui.editorui.common.MessageKey;
import at.felixb.fountainizer.ui.editorui.common.Messages;
import at.felixb.fountainizer.ui.editorui.parser.dialect.CharacterNotes;

import java.util.stream.Stream;

/**
 * The genders a character can be given from a list. The script keeps a gender as an English word, so it reads the
 * same in every language; the editor shows it in its own language. Own words are kept and shown as they are.
 */
public enum Gender {
    MALE(CharacterNotes.MALE, MessageKey.CHARACTERS_GENDER_MALE),
    FEMALE(CharacterNotes.FEMALE, MessageKey.CHARACTERS_GENDER_FEMALE),
    DIVERSE(CharacterNotes.DIVERSE, MessageKey.CHARACTERS_GENDER_DIVERSE),
    UNKNOWN(CharacterNotes.UNKNOWN, MessageKey.CHARACTERS_GENDER_UNKNOWN);

    private final String kept;
    private final MessageKey messageKey;

    Gender(String kept, MessageKey messageKey) {
        this.kept = kept;
        this.messageKey = messageKey;
    }

    /** The word in the script: "male". */
    String kept() {
        return kept;
    }

    /** The word in the editor: "männlich" in German. */
    String shown() {
        return Messages.get(messageKey);
    }

    /**
     * A gender from the script, as the editor shows it: "male" is "männlich". The script holds what the editor wrote,
     * so only the exact word counts.
     */
    public static String toShown(String kept) {
        return Stream.of(values()).filter(gender -> gender.kept.equals(kept)).findFirst().map(Gender::shown)
                .orElse(kept);
    }

    /**
     * A gender as the user chose or typed it, as the script keeps it: "männlich" is "male". A person typed it, so
     * spaces around it and capitals do not matter, and the word of the script is understood too.
     */
    static String toKept(String typed) {
        String word = typed == null ? "" : typed.strip();
        return Stream.of(values())
                .filter(gender -> word.equalsIgnoreCase(gender.shown()) || word.equalsIgnoreCase(gender.kept))
                .map(Gender::kept)
                .findFirst().orElse(word);
    }
}
