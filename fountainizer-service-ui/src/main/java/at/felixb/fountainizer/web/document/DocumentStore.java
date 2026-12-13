package at.felixb.fountainizer.web.document;

import at.felixb.energa.crdt.api.Document;
import at.felixb.energa.presence.api.PresenceRegistry;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** In-memory document store: documents are lost on restart. */
@Service
public class DocumentStore {

    private final Map<UUID, LiveDocument> documents = new ConcurrentHashMap<>();

    public LiveDocument create(String name, String owner) {
        DocumentInfo info = new DocumentInfo(
                UUID.randomUUID(),
                orDefault(name, "Untitled"),
                orDefault(owner, "Anonymous"),
                Instant.now());

        Document document = Document.create();
        LiveDocument live = new LiveDocument(info, document, PresenceRegistry.create(document));
        documents.put(info.id(), live);
        return live;
    }

    public Optional<LiveDocument> find(UUID id) {
        return Optional.ofNullable(documents.get(id));
    }

    private static String orDefault(String value, String fallback) {
        if (value == null || value.isBlank()) return fallback;
        String trimmed = value.trim();
        return trimmed.length() > 200 ? trimmed.substring(0, 200) : trimmed;
    }
}
