package at.hsol.fountainizer.printer.json.records;

/** {@code kind = "character"}: one character and its statistics. */
public record CharacterRecord(String kind, String name, int takes, Integer firstTake, Integer lastTake,
                              int gender, int age, boolean empty) {
    public CharacterRecord(String name, int takes, Integer firstTake, Integer lastTake, int gender, int age,
                           boolean empty) {
        this("character", name, takes, firstTake, lastTake, gender, age, empty);
    }
}
