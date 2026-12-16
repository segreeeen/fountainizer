package at.felixb.fountainizer.parser;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What the parser keeps for the metadata of a result: the notes and boneyard it found, and what parser extensions put
 * into the result. Everything else in the metadata comes from the dialect.
 */
final class ParserMetaData {

    /** Notes and boneyard as the CommentParser found them; the index is the id of their marker. */
    private final List<CommentInfo> comments = new ArrayList<>();
    /** Line number where the body starts; notes before it are on the title page. */
    private int bodyStartLineNr = 0;
    /** What extensions put into the result, by key. */
    private final Map<String, Object> extras = new LinkedHashMap<>();

    /** Keeps a note or boneyard; its id for the marker in the text: unique per parse, never negative. */
    int addComment(CommentInfo comment) {
        comments.add(comment);
        return comments.size() - 1;
    }

    void bodyStartsAt(int lineNr) {
        this.bodyStartLineNr = lineNr;
    }

    /** The notes in the body, in their order; not those on the title page, and no boneyard. */
    List<ParserNote> getNotes() {
        return comments.stream()
                .filter(comment -> comment.kind() == CommentInfo.Kind.NOTE && comment.line() >= bodyStartLineNr)
                .map(ParserNote::new)
                .toList();
    }

    void putExtra(String key, Object value) {
        extras.put(key, value);
    }

    Map<String, Object> getExtras() {
        return Collections.unmodifiableMap(extras);
    }
}
