package at.hsol.fountainizer.web.dto;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;

@JsonTypeInfo(
        use = JsonTypeInfo.Id.NAME,
        include = JsonTypeInfo.As.PROPERTY,
        property = "kind"
)
@JsonSubTypes({
        @JsonSubTypes.Type(value = WireRawCaret.class, name = "caret"),
        @JsonSubTypes.Type(value = WireRawSelection.class, name = "selection")
})
public sealed interface WireRaw permits WireRawCaret, WireRawSelection {
}
