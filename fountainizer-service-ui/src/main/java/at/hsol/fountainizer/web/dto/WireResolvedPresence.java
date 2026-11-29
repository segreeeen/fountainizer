package at.hsol.fountainizer.web.dto;

import at.felixb.energa.presence.ResolvedPresence;

import java.util.List;

/* =========================
   ResolvedPresence (wire)
   ========================= */
public record WireResolvedPresence(
        String sessionId,
        long seq,
        String metaBlob,
        List<WireResolved> resolutions
) {
    public static WireResolvedPresence fromDomain(ResolvedPresence presence) {
        return new WireResolvedPresence(
                presence.sessionId(),
                presence.seq(),
                presence.metaBlob(),
                presence.resolutions().stream()
                        .map(WireResolved::fromDomain)
                        .toList()
        );
    }
}
