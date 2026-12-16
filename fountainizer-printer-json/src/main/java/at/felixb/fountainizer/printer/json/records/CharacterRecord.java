package at.felixb.fountainizer.printer.json.records;

/** {@code kind = "character"}: one character and its statistics. */
public record CharacterRecord(String kind, String name, String displayName, int takes, Integer firstTake,
                              Integer lastTake) {
    public CharacterRecord(String name, String displayName, int takes, Integer firstTake, Integer lastTake) {
        this("character", name, displayName, takes, firstTake, lastTake);
    }
}
