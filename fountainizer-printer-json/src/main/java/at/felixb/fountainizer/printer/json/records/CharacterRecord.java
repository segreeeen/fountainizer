package at.felixb.fountainizer.printer.json.records;

/** {@code kind = "character"}: one character and its statistics. */
public record CharacterRecord(String kind, String name, String displayName, int takes, Integer firstTake, Integer lastTake,
                              int gender, int age, boolean empty) {
    public CharacterRecord(String name, String displayName, int takes, Integer firstTake, Integer lastTake,
                           int gender, int age, boolean empty) {
        this("character", name, displayName, takes, firstTake, lastTake, gender, age, empty);
    }
}
