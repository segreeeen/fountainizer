package at.hsol.fountainizer.printer.json.records;

import java.util.List;

/**
 * {@code kind = "line"}: one line of the content. {@code nr} is the parser line number, {@code body} the index
 * in the body view ({@code Content.get(int)}), {@code null} for lines before the body.
 */
public record LineRecord(String kind, int nr, Integer body, String type, String heading, int take, boolean dual,
                         Integer prev, Integer next, String text, List<PartRecord> parts) {
    public LineRecord(int nr, Integer body, String type, String heading, int take, boolean dual,
                      Integer prev, Integer next, String text, List<PartRecord> parts) {
        this("line", nr, body, type, heading, take, dual, prev, next, text, parts);
    }
}
