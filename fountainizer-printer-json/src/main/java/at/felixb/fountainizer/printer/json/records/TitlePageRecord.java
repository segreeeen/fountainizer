package at.felixb.fountainizer.printer.json.records;

/** {@code kind = "titlepage"}: one title page entry. */
public record TitlePageRecord(String kind, String type, int nr, String text) {
    public TitlePageRecord(String type, int nr, String text) {
        this("titlepage", type, nr, text);
    }
}
