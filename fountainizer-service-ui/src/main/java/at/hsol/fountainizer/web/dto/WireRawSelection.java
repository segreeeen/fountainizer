package at.hsol.fountainizer.web.dto;

public record WireRawSelection(
        int startPos,
        Integer startGravity,
        int endPos,
        Integer endGravity,
        int direction
) implements WireRaw { }
