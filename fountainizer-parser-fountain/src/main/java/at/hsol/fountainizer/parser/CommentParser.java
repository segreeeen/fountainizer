package at.hsol.fountainizer.parser;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class CommentParser extends Pass<ParserObject> {
    private static final Pattern BLOCK_COMMENT = Pattern.compile("/\\*([\\s\\S]*?)\\*/");

    @Override
    public ParserObject apply(ParserObject parserObject) {
        Matcher m = BLOCK_COMMENT.matcher(parserObject.text());

        StringBuffer out = new StringBuffer();

        while (m.find()) {
            String contentText = m.group(1);

            int id = parserObject.content().addComment(new CommentInfo(contentText));

            // Keep the line breaks of the comment: one marker per line, so every line after it keeps its number
            // (Line#getLineNr). Lines with only a marker become COMMENT lines, invisible to their neighbors.
            String marker = "[!fzr[" + id + "]!]";
            String[] commentLines = m.group().split("\n", -1);
            String replacement = String.join("\n", java.util.Collections.nCopies(commentLines.length, marker));
            m.appendReplacement(out, Matcher.quoteReplacement(replacement));
        }

        m.appendTail(out);

        return new ParserObject(out.toString(), parserObject.content(), parserObject.metaData());
    }

}
