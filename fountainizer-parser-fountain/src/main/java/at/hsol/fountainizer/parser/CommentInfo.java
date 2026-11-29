package at.hsol.fountainizer.parser;

import java.util.Objects;

public class CommentInfo {
    public final String comment;
    private int startPos;

    public CommentInfo(String comment) {
        this.comment = comment;
    }

    @Override
    public boolean equals(Object o) {
        if (o == null || getClass() != o.getClass()) return false;
        CommentInfo that = (CommentInfo) o;
        return Objects.equals(comment, that.comment);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(comment);
    }

    public void setStartPos(int startPos) {
        this.startPos = startPos;
    }

    public int getStartPos() {
        return startPos;
    }
}
