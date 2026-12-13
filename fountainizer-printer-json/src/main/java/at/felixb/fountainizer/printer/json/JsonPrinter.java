package at.felixb.fountainizer.printer.json;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.core.api.parser.CharacterInfo;
import at.felixb.fountainizer.core.api.parser.Content;
import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.MetaData;
import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.parser.extension.CustomLineType;
import at.felixb.fountainizer.core.api.printer.StringPrinter;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.printer.json.records.CharacterRecord;
import at.felixb.fountainizer.printer.json.records.LineRecord;
import at.felixb.fountainizer.printer.json.records.MetaRecord;
import at.felixb.fountainizer.printer.json.records.PartRecord;
import at.felixb.fountainizer.printer.json.records.TitlePageRecord;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Prints a parser result as JSON Lines (https://jsonlines.org): one JSON object per output line, each with a
 * {@code kind} field. The order is fixed, so equal parser results always give equal output:
 * <ol>
 *     <li>{@code meta}: line count of the body and the metadata counters</li>
 *     <li>{@code titlepage}: title page entries, sorted by type, then in script order</li>
 *     <li>{@code line}: every line of the content in iterator order (title page included). {@code nr} is
 *     {@link Line#getLineNr()}, {@code body} the index under which {@link Content#get(int)} returns the line
 *     ({@code null} for lines before the body)</li>
 *     <li>{@code character}: characters in the order {@link MetaData#getCharacters()} returns them</li>
 * </ol>
 * The records in {@code at.felixb.fountainizer.printer.json.records} define the fields; Jackson writes them.
 */
class JsonPrinter implements StringPrinter {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private Options options;

    JsonPrinter(Options options) {
        this.options = options;
    }

    @Override
    public void setOptions(Options options) {
        this.options = options;
    }

    @Override
    public String printToString(ParserResult result) {
        Content content = result.content();
        MetaData meta = result.metaData();
        List<Object> records = new ArrayList<>();

        records.add(new MetaRecord(content.getLineCount(), meta.getCharacterLines(), meta.getHeading(),
                meta.getDialogue(), meta.getParenthetical(), meta.getTransition(), meta.getAction(),
                meta.getLyrics(), meta.getCentered(), meta.getEmpty()));

        content.getTitlepageLines().entrySet().stream()
                .sorted(Map.Entry.comparingByKey(Comparator.comparing(LineType::name)))
                .forEach(e -> e.getValue().forEach(l ->
                        records.add(new TitlePageRecord(e.getKey().name(), l.getLineNr(), l.getText()))));

        Map<Line, Integer> bodyIndex = new HashMap<>();
        for (int i = 0; i < content.getLineCount(); i++) {
            bodyIndex.put(content.get(i), i);
        }
        for (Line l : content) {
            records.add(new LineRecord(
                    l.getLineNr(),
                    bodyIndex.get(l),
                    nameOf(l.getLineType()),
                    nameOf(l.getHeadingType()),
                    l.getLineTypeNumber(),
                    l.isDualDialogue(),
                    l.hasPrev() ? l.getPrev().getLineNr() : null,
                    l.hasNext() ? l.getNext().getLineNr() : null,
                    l.getText(),
                    parts(l),
                    l.getCustomType().map(CustomLineType::id).orElse(null)));
        }

        List<? extends CharacterInfo> characters = meta.getCharacters();
        if (characters != null) {
            for (CharacterInfo c : characters) {
                records.add(new CharacterRecord(c.getName(), c.getDisplayName(), c.getTakes(), c.getFirstTake(), c.getLastTake(),
                        c.getGender(), c.getAge(), c.isEmpty()));
            }
        }

        StringBuilder out = new StringBuilder();
        try {
            for (Object r : records) {
                out.append(MAPPER.writeValueAsString(r)).append('\n');
            }
        } catch (JsonProcessingException e) {
            throw new UncheckedIOException(e);
        }
        return out.toString();
    }

    private static List<PartRecord> parts(Line l) {
        if (l.emptyText()) {
            return List.of();
        }
        return l.getRichString().getStylizedTextParts().stream()
                .map(p -> new PartRecord(p.getText(), p.isBold(), p.isItalic(), p.isUnderline(), p.isComment()))
                .toList();
    }

    private static String nameOf(Enum<?> e) {
        return e == null ? null : e.name();
    }
}
