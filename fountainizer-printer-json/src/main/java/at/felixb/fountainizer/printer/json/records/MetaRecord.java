package at.felixb.fountainizer.printer.json.records;

/** {@code kind = "meta"}: body line count and metadata counters. */
public record MetaRecord(String kind, int lineCount, int characterLines, int heading, int dialogue,
                         int parenthetical, int transition, int action, int lyrics, int centered, int empty) {
    public MetaRecord(int lineCount, int characterLines, int heading, int dialogue, int parenthetical,
                      int transition, int action, int lyrics, int centered, int empty) {
        this("meta", lineCount, characterLines, heading, dialogue, parenthetical, transition, action, lyrics,
                centered, empty);
    }
}
