package at.hsol.fountainizer.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record EditorMessage(
        Type type,

        // INSERT
        Integer position,
        String text,

        // DELETE
        Integer startPos,
        Integer endPos,

        // FULL
        String content,

        // optional: CRDT version / clock / seq
        Long version
) {
    public enum Type { INSERT, DELETE, FULL }
}
