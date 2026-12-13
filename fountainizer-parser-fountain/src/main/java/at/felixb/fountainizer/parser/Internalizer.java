package at.felixb.fountainizer.parser;

import java.util.List;
import java.util.regex.Pattern;

public class Internalizer extends Pass<ParserObject> {

    /** Characters removed from every line. */
    private static final Pattern REMOVED_CHARS = Pattern.compile("[\\t\\n\\r\uFFFD\uFEFF\u0084]");

    @Override
    public ParserObject apply(ParserObject parserObject) {
        List<String> lines = List.of(parserObject.text().split("\n"));
        lines.stream().map(Internalizer::cleanText).forEach(parserObject.content()::addLine);

        return parserObject;
    }


    private static String cleanText(String text) {
        return REMOVED_CHARS.matcher(text).replaceAll("").trim();
    }
}
