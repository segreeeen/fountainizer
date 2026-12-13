package at.felixb.fountainizer.web.collab;

import at.felixb.fountainizer.web.collab.ChangeSetApplier.InvalidChangeSetException;
import at.felixb.fountainizer.web.document.DocumentStore;
import at.felixb.fountainizer.web.document.LiveDocument;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Collaborative editing over a WebSocket at {@code /ws?doc=<uuid>}, following the {@code @codemirror/collab} model.
 * <p>
 * The server owns the document and a version (= number of accepted updates). A client pushes its unconfirmed
 * changes together with the version they are based on; the push is accepted only if that is the current version.
 * Otherwise the client rebases its changes onto the updates it receives and pushes again. Accepted updates are
 * broadcast to all clients, including the sender, which takes them as confirmation. Positions are therefore always
 * interpreted against the version they were made on, and concurrent edits cannot land at the wrong place.
 * <p>
 * Everything that touches a document happens under its lock, including sending, so all clients see the same order.
 *
 * <h2>Messages</h2>
 * <pre>
 * client → server
 *   HELLO     {version?, name}                     first message, again after every reconnect
 *   PUSH      {version, updates: [{clientID, changes}]}
 *   PRESENCE  {seq, version, name, anchor, head}
 *
 * server → client
 *   WELCOME         {sessionId}                    right after connecting
 *   FULL            {content, version}             answer to HELLO when catching up is not possible
 *   JOINED          {version}                      after the catch-up; from now on pushes are accepted
 *   UPDATES         {version, updates}             version = version before these updates
 *   PUSH_REJECTED   {version}
 *   PRESENCE_STATE  {version, sessions: {sessionId: {name, caret, from?, to?}}}
 *   VIEWERS         {count}
 * </pre>
 */
@Component
public class CollabSocketHandler extends TextWebSocketHandler {

    private static final Logger log = LoggerFactory.getLogger(CollabSocketHandler.class);

    static final int MESSAGE_SIZE_LIMIT = 4 * 1024 * 1024;
    private static final int SEND_TIME_LIMIT_MS = 10_000;
    private static final int SEND_BUFFER_LIMIT = 16 * 1024 * 1024;
    private static final int MAX_CLIENT_ID_LENGTH = 128;

    /** Close code for an unknown document (application range 4000-4999). */
    static final CloseStatus DOCUMENT_NOT_FOUND = new CloseStatus(4404, "document not found");

    private final DocumentStore store;
    private final ObjectMapper om;

    /** Per connection state, keyed by the raw session id. */
    private final Map<String, Connection> connections = new ConcurrentHashMap<>();

    /** Joined sessions per document. Only modified while holding the document's lock. */
    private final Map<UUID, Set<Connection>> joined = new ConcurrentHashMap<>();

    private record Connection(String id, WebSocketSession session, LiveDocument doc) {
    }

    public CollabSocketHandler(DocumentStore store, ObjectMapper om) {
        this.store = store;
        this.om = om;
    }

    // ------------------------------------------------------------------ lifecycle

    @Override
    public void afterConnectionEstablished(WebSocketSession raw) throws Exception {
        raw.setTextMessageSizeLimit(MESSAGE_SIZE_LIMIT);

        Optional<LiveDocument> doc = documentIdOf(raw).flatMap(store::find);
        if (doc.isEmpty()) {
            raw.close(DOCUMENT_NOT_FOUND);
            return;
        }

        // A plain session must not be sent to from several threads at once.
        WebSocketSession session = new ConcurrentWebSocketSessionDecorator(raw, SEND_TIME_LIMIT_MS, SEND_BUFFER_LIMIT);
        Connection c = new Connection(raw.getId(), session, doc.get());
        connections.put(c.id(), c);

        ObjectNode welcome = message("WELCOME");
        welcome.put("sessionId", c.id());
        send(c, welcome);
    }

    @Override
    public void afterConnectionClosed(WebSocketSession raw, CloseStatus status) {
        Connection c = connections.remove(raw.getId());
        if (c == null) return;

        LiveDocument doc = c.doc();
        doc.lock().lock();
        try {
            Set<Connection> set = joined.get(doc.info().id());
            if (set == null || !set.remove(c)) return; // never joined
            if (set.isEmpty()) joined.remove(doc.info().id());

            doc.presence().deletePresence(c.id());
            broadcastViewers(doc);
            broadcastPresence(doc);
        } finally {
            doc.lock().unlock();
        }
    }

    // ------------------------------------------------------------------ inbound

    @Override
    protected void handleTextMessage(WebSocketSession raw, TextMessage message) {
        Connection c = connections.get(raw.getId());
        if (c == null) return;

        JsonNode msg;
        try {
            msg = om.readTree(message.getPayload());
        } catch (IOException e) {
            log.debug("Dropping unparsable message from {}", c.id());
            return;
        }

        LiveDocument doc = c.doc();
        doc.lock().lock();
        try {
            switch (msg.path("type").asText("")) {
                case "HELLO" -> onHello(c, msg);
                case "PUSH" -> { if (isJoined(c)) onPush(c, msg); }
                case "PRESENCE" -> { if (isJoined(c)) onPresence(c, msg); }
                default -> log.debug("Ignoring message of unknown type from {}", c.id());
            }
        } catch (RuntimeException e) {
            log.error("Error while handling a message from {} for document {}", c.id(), doc.info().id(), e);
        } finally {
            doc.lock().unlock();
        }
    }

    private void onHello(Connection c, JsonNode msg) {
        LiveDocument doc = c.doc();
        Set<Connection> set = joined.computeIfAbsent(doc.info().id(), __ -> ConcurrentHashMap.newKeySet());

        // Joining and catching up under the same lock: the client gets every later update exactly once.
        // A HELLO from an already joined client is a resync request and only repeats the catch-up.
        boolean newlyJoined = set.add(c);
        if (newlyJoined) doc.presence().addPresence(c.id());

        Optional<List<JsonNode>> missed = msg.path("version").canConvertToLong()
                ? doc.updatesSince(msg.get("version").asLong())
                : Optional.empty();

        if (missed.isPresent()) {
            if (!missed.get().isEmpty()) send(c, updatesMessage(doc.version() - missed.get().size(), missed.get()));
        } else {
            ObjectNode full = message("FULL");
            full.put("content", doc.document().render());
            full.put("version", doc.version());
            send(c, full);
        }

        ObjectNode joinedMsg = message("JOINED");
        joinedMsg.put("version", doc.version());
        send(c, joinedMsg);

        if (newlyJoined) broadcastViewers(doc);
        send(c, presenceMessage(doc));
    }

    private void onPush(Connection c, JsonNode msg) {
        LiveDocument doc = c.doc();
        JsonNode updates = msg.get("updates");
        if (!msg.path("version").canConvertToLong() || updates == null || !updates.isArray() || updates.isEmpty()) {
            return;
        }

        if (msg.get("version").asLong() != doc.version()) {
            // The client has not seen all updates yet. They are on their way; it will rebase and push again.
            ObjectNode rejected = message("PUSH_REJECTED");
            rejected.put("version", doc.version());
            send(c, rejected);
            return;
        }

        long versionBefore = doc.version();
        ArrayNode accepted = om.createArrayNode();
        for (JsonNode update : updates) {
            String clientId = update.path("clientID").asText("");
            JsonNode changes = update.get("changes");
            try {
                if (clientId.isEmpty() || clientId.length() > MAX_CLIENT_ID_LENGTH) {
                    throw new InvalidChangeSetException("missing or invalid clientID");
                }
                ChangeSetApplier.apply(doc.document(), changes);
            } catch (InvalidChangeSetException e) {
                // Updates before this one were applied and are broadcast below. The client will notice that
                // its remaining changes were not confirmed and reload (see client: "resync").
                log.warn("Invalid update from {} for document {}: {}", c.id(), doc.info().id(), e.getMessage());
                break;
            }

            ObjectNode clean = om.createObjectNode();
            clean.put("clientID", clientId);
            clean.set("changes", changes);
            doc.appendUpdate(clean);
            accepted.add(clean);
        }

        if (accepted.isEmpty()) {
            ObjectNode rejected = message("PUSH_REJECTED");
            rejected.put("version", doc.version());
            rejected.put("invalid", true);
            send(c, rejected);
            return;
        }

        broadcast(doc, updatesMessage(versionBefore, accepted));
        broadcastPresence(doc); // carets of everybody else moved
    }

    private void onPresence(Connection c, JsonNode msg) {
        LiveDocument doc = c.doc();
        if (!msg.path("seq").canConvertToLong() || !msg.path("version").canConvertToLong()
                || !msg.path("anchor").isInt() || !msg.path("head").isInt()) {
            return;
        }

        // Positions refer to the client's version. Map them through the updates it has not seen yet.
        Optional<List<JsonNode>> missed = doc.updatesSince(msg.get("version").asLong());
        if (missed.isEmpty()) return; // too old, the client will send a fresh one
        int anchor = msg.get("anchor").intValue();
        int head = msg.get("head").intValue();
        for (JsonNode update : missed.get()) {
            anchor = ChangeSetApplier.mapPos(update.get("changes"), anchor, 1);
            head = ChangeSetApplier.mapPos(update.get("changes"), head, 1);
        }

        int length = doc.document().render().length();
        anchor = Math.max(0, Math.min(anchor, length));
        head = Math.max(0, Math.min(head, length));

        String name = PresenceJson.sanitizeName(msg.path("name").asText(""));
        doc.presence().updatePresence(c.id(), msg.get("seq").asLong(), PresenceJson.metaBlob(om, name),
                PresenceJson.toRaw(anchor, head));
        broadcastPresence(doc);
    }

    // ------------------------------------------------------------------ outbound (caller holds the document lock)

    private ObjectNode message(String type) {
        ObjectNode msg = om.createObjectNode();
        msg.put("type", type);
        return msg;
    }

    private ObjectNode updatesMessage(long version, List<JsonNode> updates) {
        ObjectNode msg = message("UPDATES");
        msg.put("version", version);
        msg.set("updates", om.createArrayNode().addAll(updates));
        return msg;
    }

    private ObjectNode updatesMessage(long version, ArrayNode updates) {
        ObjectNode msg = message("UPDATES");
        msg.put("version", version);
        msg.set("updates", updates);
        return msg;
    }

    private ObjectNode presenceMessage(LiveDocument doc) {
        ObjectNode msg = message("PRESENCE_STATE");
        msg.put("version", doc.version());
        msg.set("sessions", PresenceJson.toJson(om, doc.presence().getResolvedState()));
        return msg;
    }

    private void broadcastPresence(LiveDocument doc) {
        broadcast(doc, presenceMessage(doc));
    }

    private void broadcastViewers(LiveDocument doc) {
        ObjectNode msg = message("VIEWERS");
        msg.put("count", joined.getOrDefault(doc.info().id(), Set.of()).size());
        broadcast(doc, msg);
    }

    private boolean isJoined(Connection c) {
        return joined.getOrDefault(c.doc().info().id(), Set.of()).contains(c);
    }

    private void broadcast(LiveDocument doc, ObjectNode msg) {
        TextMessage text = new TextMessage(msg.toString());
        for (Connection c : joined.getOrDefault(doc.info().id(), Set.of())) {
            send(c, text);
        }
    }

    private void send(Connection c, ObjectNode msg) {
        send(c, new TextMessage(msg.toString()));
    }

    private void send(Connection c, TextMessage text) {
        if (!c.session().isOpen()) return;
        try {
            c.session().sendMessage(text);
        } catch (IOException | RuntimeException e) {
            log.debug("Could not send to {}: {}", c.id(), e.getMessage());
        }
    }

    private static Optional<UUID> documentIdOf(WebSocketSession session) {
        if (session.getUri() == null) return Optional.empty();
        String value = UriComponentsBuilder.fromUri(session.getUri()).build().getQueryParams().getFirst("doc");
        try {
            return Optional.ofNullable(value).map(UUID::fromString);
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
