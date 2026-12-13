package at.felixb.fountainizer.parser;

public class PreProcessing extends Pass<ParserObject> {

    @Override
    public ParserObject apply(ParserObject parserObject) {
        String text = parserObject.text();
        String textTrimmed = text.trim();
        // the trim removes empty lines at the start; count them so line numbers stay those of the original text
        int start = text.indexOf(textTrimmed.isEmpty() ? text : textTrimmed);
        long leadingLines = text.substring(0, Math.max(start, 0)).chars().filter(ch -> ch == '\n').count();
        parserObject.content().setFirstLineNr((int) leadingLines);
        return new ParserObject(textTrimmed, parserObject.content(), parserObject.metaData());
    }
}
