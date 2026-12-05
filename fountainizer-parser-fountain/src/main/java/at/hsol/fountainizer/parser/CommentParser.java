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

            String marker = "[!fzr[" + id + "]!]";
            m.appendReplacement(out, Matcher.quoteReplacement(marker));
        }

        m.appendTail(out);

        return new ParserObject(out.toString(), parserObject.content(), parserObject.metaData());
    }

}
