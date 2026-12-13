package at.felixb.fountainizer.printer.json.records;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

/**
 * {@code kind = "line"}: one line of the content. {@code nr} is the parser line number, {@code body} the index
 * in the body view ({@code Content.get(int)}), {@code null} for lines before the body. {@code custom} is the id of the
 * type of a parser extension for a line of {@code type} {@code CUSTOM}; it is left out for all other lines.
 */
public record LineRecord(String kind, int nr, Integer body, String type, String heading, int take, boolean dual,
                         Integer prev, Integer next, String text, List<PartRecord> parts,
                         @JsonInclude(JsonInclude.Include.NON_NULL) String custom) {
    public LineRecord(int nr, Integer body, String type, String heading, int take, boolean dual,
                      Integer prev, Integer next, String text, List<PartRecord> parts, String custom) {
        this("line", nr, body, type, heading, take, dual, prev, next, text, parts, custom);
    }
}
