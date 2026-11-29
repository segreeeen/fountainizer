package at.hsol.fountainizer.web.dto;

import at.felixb.energa.presence.Direction;
import com.fasterxml.jackson.annotation.JsonTypeName;

@JsonTypeName("selection")
public record WireResolvedSelection(int startIndex, int endIndex, Direction direction) implements WireResolved {}
