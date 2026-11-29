package at.hsol.fountainizer.web.dto;

import at.felixb.energa.presence.Resolved;
import at.felixb.energa.presence.ResolvedCaret;
import at.felixb.energa.presence.ResolvedSelection;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;

/**
 * Polymorphic wire type.
 * We send: { kind: "caret", position: ... } or { kind: "selection", startIndex:..., endIndex:..., direction:... }
 */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, include = JsonTypeInfo.As.PROPERTY, property = "kind")
@JsonSubTypes({
        @JsonSubTypes.Type(value = WireResolvedCaret.class, name = "caret"),
        @JsonSubTypes.Type(value = WireResolvedSelection.class, name = "selection")
})
public sealed interface WireResolved permits WireResolvedCaret, WireResolvedSelection {

    static WireResolved fromDomain(Resolved r) {
        if (r == null) return null;

        if (r instanceof ResolvedCaret c) {
            return new WireResolvedCaret(c.position());
        }

        if (r instanceof ResolvedSelection s) {
            return new WireResolvedSelection(s.getStartIndex(), s.getEndIndex(), s.getDirection());
        }

        // If energa adds new types later, we want to fail loudly but clearly:
        throw new IllegalArgumentException("Unsupported Resolved type: " + r.getClass().getName());
    }
}
