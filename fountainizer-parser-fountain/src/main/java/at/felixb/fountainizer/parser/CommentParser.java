package at.felixb.fountainizer.parser;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Takes out what is not printed: boneyard ({@code /* … *}{@code /}) and notes ({@code [[ … ]]}). A note may span
 * lines but not an empty line, as in Fountain; an unclosed {@code [[} so stays text instead of hiding the rest.
 */
public class CommentParser extends Pass<ParserObject> {
    private static final Pattern BLOCK_COMMENT = Pattern.compile(
            "/\\*([\\s\\S]*?)\\*/|\\[\\[((?:(?!\\n[ \\t]*\\n)[\\s\\S])*?)]]");

    @Override
    public ParserObject apply(ParserObject parserObject) {
        String text = parserObject.text();
        Matcher m = BLOCK_COMMENT.matcher(text);
        Positions positions = new Positions(text, parserObject.content().firstLineNr());

        StringBuffer out = new StringBuffer();

        while (m.find()) {
            boolean boneyard = m.group(1) != null;
            String contentText = boneyard ? m.group(1) : m.group(2);
            int line = positions.lineOf(m.start());
            int column = m.start() - positions.lineStart();
            int endLine = positions.lineOf(m.end());
            int endColumn = m.end() - positions.lineStart();

            int id = parserObject.metaData().addComment(new CommentInfo(
                    boneyard ? CommentInfo.Kind.BONEYARD : CommentInfo.Kind.NOTE, contentText,
                    line, column, endLine, endColumn));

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

    /**
     * Line and start of the line for positions in the text, asked for in increasing order (as the comments are
     * found): the text is read once.
     */
    private static final class Positions {
        private final String text;
        private int line;
        private int lineStart;
        private int scanned;

        /** @param firstLineNr the number of the text's first line (empty lines before it were cut off) */
        Positions(String text, int firstLineNr) {
            this.text = text;
            this.line = firstLineNr;
        }

        int lineOf(int position) {
            for (; scanned < position; scanned++) {
                if (text.charAt(scanned) == '\n') {
                    line++;
                    lineStart = scanned + 1;
                }
            }
            return line;
        }

        /** Where the line of the last position asked for starts. */
        int lineStart() {
            return lineStart;
        }
    }

}
