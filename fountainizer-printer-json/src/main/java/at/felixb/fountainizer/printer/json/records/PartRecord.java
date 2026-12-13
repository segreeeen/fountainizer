package at.felixb.fountainizer.printer.json.records;

/** One emphasis part of a line's text. */
public record PartRecord(String text, boolean bold, boolean italic, boolean underline, boolean comment) {
}
