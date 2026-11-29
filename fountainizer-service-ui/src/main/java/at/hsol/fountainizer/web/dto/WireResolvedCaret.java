package at.hsol.fountainizer.web.dto;

import com.fasterxml.jackson.annotation.JsonTypeName;

@JsonTypeName("caret")
public record WireResolvedCaret(int position) implements WireResolved {}
