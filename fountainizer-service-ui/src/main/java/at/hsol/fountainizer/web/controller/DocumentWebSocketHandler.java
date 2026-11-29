package at.hsol.fountainizer.web.controller;

import at.felixb.energa.crdt.Document;
import at.felixb.energa.crdt.OperationFactory;
import at.felixb.energa.crdt.UserOperation;
import at.felixb.energa.presence.PresenceRegistry;
import at.felixb.energa.presence.Raw;
import at.felixb.energa.presence.ResolvedState;

import at.hsol.fountainizer.web.dto.EditorMessage;
import at.hsol.fountainizer.web.dto.WireRaw;
import at.hsol.fountainizer.web.dto.WireRawMapper;
import at.hsol.fountainizer.web.dto.WireResolvedState;
import at.hsol.fountainizer.web.service.EditorService;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.*;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.CopyOnWriteArraySet;
import java.util.concurrent.locks.ReentrantLock;

@Component
public class DocumentWebSocketHandler extends TextWebSocketHandler {

    private final ObjectMapper om;
    private final EditorService editorService;

    private final ConcurrentMap<UUID, CopyOnWriteArraySet<WebSocketSession>> docSessions = new ConcurrentHashMap<>();
    private final ConcurrentMap<String, UUID> sessionDoc = new ConcurrentHashMap<>();

    // Lock per document id to serialize apply()+render()
    private final ConcurrentMap<UUID, ReentrantLock> docLocks = new ConcurrentHashMap<>();

    @Autowired
    public DocumentWebSocketHandler(EditorService editorService, ObjectMapper objectMapper) {
        this.editorService = editorService;
        this.om = objectMapper;
    }

    // Client -> Server presence payload
    public record PresenceUpdatePayload(long seq, String metaBlob, JsonNode rawList) {}

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        session.setTextMessageSizeLimit(10 * 1024 * 1024); // 10 MB
        session.setBinaryMessageSizeLimit(10 * 1024 * 1024);

        UUID docId = (UUID) session.getAttributes().get("docId");
        if (docId == null) {
            session.close(CloseStatus.BAD_DATA);
            return;
        }

        sessionDoc.put(session.getId(), docId);
        docSessions.computeIfAbsent(docId, __ -> new CopyOnWriteArraySet<>()).add(session);

        Document document = editorService.getDocument(docId);
        if (document == null) {
            session.close(CloseStatus.BAD_DATA);
            return;
        }

        // Presence: register session
        PresenceRegistry pr = editorService.getPresenceRegistry(docId);
        if (pr != null) {
            pr.addPresence(session.getId());
        }

        // Send current full document on join (serialize with lock)
        ReentrantLock lock = docLocks.computeIfAbsent(docId, __ -> new ReentrantLock());
        lock.lock();
        try {
            String full = document.render();
            EditorMessage fullMsg = new EditorMessage(
                    EditorMessage.Type.FULL,
                    null, null,
                    null, null,
                    full,
                    editorService.getVersion(docId)
            );
            session.sendMessage(new TextMessage(om.writeValueAsString(fullMsg)));
        } finally {
            lock.unlock();
        }

        // Notify everyone
        broadcastViewerCount(docId);
        broadcastPresenceResolvedState(docId);
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        UUID docId = sessionDoc.get(session.getId());
        if (docId == null) return;

        Document document = editorService.getDocument(docId);
        if (document == null) return;

        JsonNode root;
        try {
            root = om.readTree(message.getPayload());
        } catch (Exception e) {
            return;
        }

        // Route by "type" if present
        if (root.hasNonNull("type")) {
            String type = root.get("type").asText("");

            // --- Presence messages (envelope style) ---
            if ("PRESENCE_UPDATE".equals(type)) {
                handlePresenceUpdate(session, docId, root.get("payload"));
                return;
            }
            if ("PRESENCE_STATE_REQUEST".equals(type)) {
                sendPresenceResolvedStateTo(session, docId);
                return;
            }

            // --- Resync ---
            if ("FULL_REQUEST".equals(type)) {
                sendFullTo(session, docId);
                return;
            }

            // --- CRDT messages (client format) ---
            if ("INSERT".equals(type) || "DELETE".equals(type)) {
                handleCrdtEditorMessage(session, docId, document, root);
                return;
            }

            // Unknown typed message -> ignore
            return;
        }

        // Fallback: treat as CRDT EditorMessage if "type" missing
        handleCrdtEditorMessage(session, docId, document, root);
    }

    private void sendFullTo(WebSocketSession session, UUID docId) {
        try {
            Document document = editorService.getDocument(docId);
            if (document == null) return;

            ReentrantLock lock = docLocks.computeIfAbsent(docId, __ -> new ReentrantLock());
            lock.lock();
            try {
                String full = document.render();
                long version = editorService.getVersion(docId);

                EditorMessage fullMsg = new EditorMessage(
                        EditorMessage.Type.FULL,
                        null, null,
                        null, null,
                        full,
                        version
                );

                if (session.isOpen()) {
                    session.sendMessage(new TextMessage(om.writeValueAsString(fullMsg)));
                }
            } finally {
                lock.unlock();
            }
        } catch (Exception ignored) {}
    }



    private void handleCrdtEditorMessage(
            WebSocketSession sender,
            UUID docId,
            Document document,
            JsonNode root
    ) throws Exception {

        EditorMessage incoming;
        try {
            incoming = om.treeToValue(root, EditorMessage.class);
        } catch (Exception e) {
            return;
        }
        if (incoming == null || incoming.type() == null) return;

        if (incoming.type() != EditorMessage.Type.INSERT && incoming.type() != EditorMessage.Type.DELETE) {
            return;
        }

        // opId for ACK (optional but expected by client now)
        String opId = null;
        if (root.hasNonNull("opId")) {
            opId = root.get("opId").asText(null);
        }

        // Build CRDT op from incoming
        UserOperation<?> op;
        if (incoming.type() == EditorMessage.Type.INSERT) {
            if (incoming.position() == null || incoming.position() < 0) return;
            if (incoming.text() == null) return;
            op = OperationFactory.createInsertOp(incoming.position(), incoming.text());
        } else {
            if (incoming.startPos() == null || incoming.endPos() == null) return;
            if (incoming.startPos() < 0 || incoming.endPos() < incoming.startPos()) return;
            op = OperationFactory.createDeleteOp(incoming.startPos(), incoming.endPos());
        }

        long version;

        // Serialize apply (+ optional render)
        ReentrantLock lock = docLocks.computeIfAbsent(docId, __ -> new ReentrantLock());
        lock.lock();
        try {
            op.transformToInternal(document).forEach(document::apply);
            document.render(); // keep if you rely on caches/side-effects
            version = editorService.bumpAndGetVersion(docId);
        } finally {
            lock.unlock();
        }

        // Broadcast authoritative DELTA to everyone INCLUDING sender (sender treats it as ACK via opId)
        var msg = om.createObjectNode();
        msg.put("type", "REMOTE_DELTA");
        msg.put("version", version);
        if (opId != null) msg.put("opId", opId);

        var payload = om.createObjectNode();
        if (incoming.type() == EditorMessage.Type.INSERT) {
            payload.put("kind", "INSERT");
            payload.put("position", incoming.position());
            payload.put("text", incoming.text());
        } else {
            payload.put("kind", "DELETE");
            payload.put("startPos", incoming.startPos());
            payload.put("endPos", incoming.endPos());
        }
        msg.set("payload", payload);

        TextMessage out = new TextMessage(om.writeValueAsString(msg));
        broadcastToDoc(docId, out);

        broadcastPresenceResolvedState(docId);
    }



    private void handlePresenceUpdate(WebSocketSession session, UUID docId, JsonNode payloadNode) {
        if (payloadNode == null || payloadNode.isNull()) return;

        PresenceRegistry pr = editorService.getPresenceRegistry(docId);
        if (pr == null) return;

        final PresenceUpdatePayload payload;
        try {
            payload = om.treeToValue(payloadNode, PresenceUpdatePayload.class);
        } catch (Exception e) {
            return;
        }
        if (payload == null) return;

        JsonNode rawListNode = payload.rawList();
        if (rawListNode == null || !rawListNode.isArray()) return;

        try {
            // Deserialize as WIRE types (polymorphic via "kind"), then map to domain Raw.
            List<WireRaw> wireList = om.readerForListOf(WireRaw.class).readValue(rawListNode);
            List<Raw> rawList = WireRawMapper.toDomain(wireList);

            // sessionId is ALWAYS WS session id (no spoofing)
            pr.updatePresence(session.getId(), payload.seq(), payload.metaBlob(), rawList);

            broadcastPresenceResolvedState(docId);
        } catch (Exception e) {
            // drop only this presence message; keep the websocket alive
        }
    }

    private void broadcastPresenceResolvedState(UUID docId) {
        try {
            PresenceRegistry pr = editorService.getPresenceRegistry(docId);
            if (pr == null) return;

            ResolvedState domain = pr.getResolvedState();
            WireResolvedState wire = WireResolvedState.fromDomain(domain);

            var msg = om.createObjectNode();
            msg.put("type", "PRESENCE_RESOLVED_STATE");
            msg.set("payload", om.valueToTree(wire));

            broadcastToDoc(docId, new TextMessage(om.writeValueAsString(msg)));
        } catch (Exception ignored) {}
    }

    private void sendPresenceResolvedStateTo(WebSocketSession session, UUID docId) {
        try {
            PresenceRegistry pr = editorService.getPresenceRegistry(docId);
            if (pr == null) return;

            ResolvedState domain = pr.getResolvedState();
            WireResolvedState wire = WireResolvedState.fromDomain(domain);

            var msg = om.createObjectNode();
            msg.put("type", "PRESENCE_RESOLVED_STATE");
            msg.set("payload", om.valueToTree(wire));

            if (session.isOpen()) {
                session.sendMessage(new TextMessage(om.writeValueAsString(msg)));
            }
        } catch (Exception ignored) {}
    }

    private void broadcastViewerCount(UUID docId) {
        CopyOnWriteArraySet<WebSocketSession> sessions = docSessions.get(docId);
        int count = (sessions == null) ? 0 : sessions.size();

        try {
            // Matches client: msg.type === "presence"
            var msg = om.createObjectNode();
            msg.put("type", "presence");
            msg.put("viewerCount", count);

            broadcastToDoc(docId, new TextMessage(om.writeValueAsString(msg)));
        } catch (Exception ignored) {}
    }

    private void broadcastToDoc(UUID docId, TextMessage out) {
        CopyOnWriteArraySet<WebSocketSession> sessions = docSessions.get(docId);
        if (sessions == null) return;

        for (WebSocketSession s : sessions) {
            if (s.isOpen()) {
                try {
                    s.sendMessage(out);
                } catch (Exception ignored) {}
            }
        }
    }

    private void broadcastToDocExcept(UUID docId, String excludedSessionId, TextMessage out) {
        CopyOnWriteArraySet<WebSocketSession> sessions = docSessions.get(docId);
        if (sessions == null) return;

        for (WebSocketSession s : sessions) {
            if (!s.isOpen()) continue;
            if (excludedSessionId != null && excludedSessionId.equals(s.getId())) continue;

            try {
                s.sendMessage(out);
            } catch (Exception ignored) {}
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        UUID docId = sessionDoc.remove(session.getId());
        if (docId == null) return;

        // Remove presence first (so snapshot doesn't include a ghost)
        PresenceRegistry pr = editorService.getPresenceRegistry(docId);
        if (pr != null) {
            try {
                pr.deletePresence(session.getId());
            } catch (Exception ignored) {}
        }

        CopyOnWriteArraySet<WebSocketSession> set = docSessions.get(docId);
        if (set != null) {
            set.remove(session);
            if (set.isEmpty()) {
                docSessions.remove(docId);
                docLocks.remove(docId);
            }
        }

        broadcastViewerCount(docId);
        broadcastPresenceResolvedState(docId);
    }
}
