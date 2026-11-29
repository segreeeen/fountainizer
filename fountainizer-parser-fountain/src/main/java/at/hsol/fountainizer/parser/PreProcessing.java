package at.hsol.fountainizer.parser;

public class PreProcessing extends Pass<ParserObject> {

    @Override
    public ParserObject apply(ParserObject parserObject) {
        String textTrimmed = parserObject.text().trim();
        return new ParserObject(textTrimmed, parserObject.content(), parserObject.metaData());
    }
}
