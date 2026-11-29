package at.hsol.fountainizer.web.dto;

import at.felixb.energa.presence.ResolvedState;

import java.util.Map;
import java.util.stream.Collectors;

/* =========================
   ResolvedState (wire)
   ========================= */
public record WireResolvedState(
        Map<String, WireResolvedPresence> stateMap,
        long documentRevision
) {
    public static WireResolvedState fromDomain(ResolvedState state) {
        return new WireResolvedState(
                state.getStateMap().entrySet().stream()
                        .collect(Collectors.toMap(
                                Map.Entry::getKey,
                                e -> WireResolvedPresence.fromDomain(e.getValue())
                        )),
                state.getDocumentRevision()
        );
    }
}
