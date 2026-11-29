package at.hsol.fountainizer.web.service;

import at.felixb.energa.crdt.Document;
import at.felixb.energa.presence.PresenceRegistry;
import at.hsol.fountainizer.web.domain.DocumentInfo;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class EditorService {

    // Replace with a real repository later (JPA, Mongo, etc.)
    private final Map<UUID, DocumentInfo> documentInfos = new ConcurrentHashMap<>();
    private final Map<UUID, Document> documents = new ConcurrentHashMap<>();
    private final Map<UUID, PresenceRegistry> presenceRegistries = new ConcurrentHashMap<>();
    private final Map<UUID, AtomicLong> versions = new ConcurrentHashMap<>();

    public long getVersion(UUID id) {
        AtomicLong v = versions.get(id);
        return (v == null) ? 0L : v.get();
    }

    public long bumpAndGetVersion(UUID id) {
        return versions.computeIfAbsent(id, __ -> new AtomicLong(0)).incrementAndGet();
    }

    public DocumentInfo getDocumentInfo(UUID id) {
        return documentInfos.get(id);
    }

    public Document getDocument(UUID id) {
        return documents.get(id);
    }

    public PresenceRegistry getPresenceRegistry(UUID id) {
        return presenceRegistries.get(id);
    }

    public DocumentInfo createDocumentWithPresence(String documentName, String userName) {
        UUID id = UUID.randomUUID(); // <-- generated in Java

        DocumentInfo docInfo = new DocumentInfo(
                id,
                documentName.trim(),
                userName.trim(),
                Instant.now(),
                this::getDocument
        );

        documentInfos.put(id, docInfo);

        Document document = Document.create();
        documents.put(id, document);

        presenceRegistries.put(id, PresenceRegistry.create(document));

        return docInfo;
    }

}
