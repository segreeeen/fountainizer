package at.felixb.fountainizer.web.collab;

import at.felixb.energa.presence.api.RawCaret;
import at.felixb.energa.presence.api.RawSelection;
import at.felixb.energa.presence.api.Resolved;
import at.felixb.energa.presence.api.ResolvedCaret;
import at.felixb.energa.presence.api.ResolvedPresence;
import at.felixb.energa.presence.api.ResolvedSelection;
import at.felixb.energa.presence.api.ResolvedState;
import at.felixb.energa.presence.internal.Raw;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Converts between the presence JSON on the WebSocket and energa's presence types.
 * <p>
 * Client → server ({@code PRESENCE} message):
 * <pre>{type: "PRESENCE", seq, name, anchor, head}</pre>
 * {@code anchor}/{@code head} are the main selection in server coordinates; anchor == head is a plain caret.
 * <p>
 * Server → client ({@code PRESENCE_STATE} message, one entry per session):
 * <pre>{sessionId: {name, caret, from, to}}</pre>
 * {@code from}/{@code to} are only present for a non-empty selection.
 */
final class PresenceJson {

    static final int MAX_NAME_LENGTH = 60;

    // energa encodes gravities and directions as -1 / 1.
    private static final int LEFT = -1;
    private static final int RIGHT = 1;

    private PresenceJson() {
    }

    /** Builds the raw presence items for a caret at {@code head} and an optional selection {@code anchor..head}. */
    static List<Raw> toRaw(int anchor, int head) {
        List<Raw> raw = new ArrayList<>(2);
        // RIGHT: the caret sticks to the character after it, so it moves along while its owner types.
        raw.add(new RawCaret(head, RIGHT));
        if (anchor != head) {
            int from = Math.min(anchor, head);
            int to = Math.max(anchor, head);
            // The selection sticks to the selected text: text typed directly before or after it is not included.
            raw.add(new RawSelection(from, RIGHT, to, LEFT, head >= anchor ? RIGHT : LEFT));
        }
        return raw;
    }

    static String metaBlob(ObjectMapper om, String name) {
        ObjectNode meta = om.createObjectNode();
        meta.put("name", name);
        return meta.toString();
    }

    static String sanitizeName(String name) {
        if (name == null) return "";
        String trimmed = name.strip();
        return trimmed.length() > MAX_NAME_LENGTH ? trimmed.substring(0, MAX_NAME_LENGTH) : trimmed;
    }

    static ObjectNode toJson(ObjectMapper om, ResolvedState state) {
        ObjectNode out = om.createObjectNode();
        for (Map.Entry<String, ResolvedPresence> e : state.getStateMap().entrySet()) {
            ResolvedPresence presence = e.getValue();
            if (presence.metaBlob() == null) continue; // connected, but has not sent any presence yet

            ObjectNode entry = om.createObjectNode();
            entry.put("name", nameFrom(om, presence.metaBlob()));

            boolean caretSet = false;
            for (Resolved r : presence.resolutions()) {
                if (r instanceof ResolvedCaret c && !caretSet) {
                    entry.put("caret", c.position());
                    caretSet = true;
                } else if (r instanceof ResolvedSelection s) {
                    entry.put("from", s.getStartIndex());
                    entry.put("to", s.getEndIndex());
                }
            }
            out.set(e.getKey(), entry);
        }
        return out;
    }

    private static String nameFrom(ObjectMapper om, String metaBlob) {
        try {
            JsonNode meta = om.readTree(metaBlob);
            return meta.path("name").asText("");
        } catch (Exception e) {
            return "";
        }
    }
}
