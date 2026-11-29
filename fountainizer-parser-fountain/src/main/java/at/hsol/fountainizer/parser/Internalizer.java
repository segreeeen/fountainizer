package at.hsol.fountainizer.parser;

import java.util.List;

public class Internalizer extends Pass<ParserObject> {

    @Override
    public ParserObject apply(ParserObject parserObject) {
        List<String> lines = List.of(parserObject.text().split("\n"));
        lines.stream().map(Internalizer::cleanText).forEach(parserObject.content()::addLine);

        return parserObject;
    }


    private static String cleanText(String text) {
        text = text.replaceAll("[\\t\\n\\r]", "");
        text = text.replaceAll("\uFFFD", "");
        text = text.replaceAll("\uFEFF", "");
        text = text.replaceAll("\u0084", "");
        text = text.trim();
        return text;
    }
}
