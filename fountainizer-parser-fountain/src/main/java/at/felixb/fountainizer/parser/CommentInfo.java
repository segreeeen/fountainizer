package at.felixb.fountainizer.parser;

/**
 * Something the {@link CommentParser} takes out of the text: a note or boneyard, with where it was. Lines count like
 * {@link at.felixb.fountainizer.core.api.parser.Line#getLineNr()}, columns count characters from 0; it ends after the
 * closing {@code ]]} or {@code *}{@code /}.
 *
 * @param kind      note or boneyard
 * @param comment   what is written between the marks
 * @param line      line of the opening mark
 * @param column    column of the opening mark
 * @param endLine   line of the closing mark
 * @param endColumn column after the closing mark
 */
public record CommentInfo(Kind kind, String comment, int line, int column, int endLine, int endColumn) {

    public enum Kind {
        /** {@code [[ … ]]} */
        NOTE,
        /** {@code /* … *}{@code /} */
        BONEYARD
    }
}
