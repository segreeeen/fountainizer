package at.hsol.fountainizer.parser;

import at.hsol.fountainizer.core.api.parser.Note;

/** A note as the parser gives it out ({@link ParserMetaData#getNotes()}). */
record ParserNote(CommentInfo comment) implements Note {

    @Override
    public String getText() {
        return comment.comment();
    }

    @Override
    public int getLine() {
        return comment.line();
    }

    @Override
    public int getColumn() {
        return comment.column();
    }

    @Override
    public int getEndLine() {
        return comment.endLine();
    }

    @Override
    public int getEndColumn() {
        return comment.endColumn();
    }
}
