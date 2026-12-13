package at.felixb.fountainizer.web.document;

import at.felixb.energa.crdt.api.Document;
import at.felixb.energa.presence.api.PresenceRegistry;
import com.fasterxml.jackson.databind.JsonNode;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.locks.ReentrantLock;

/**
 * One open document: metadata, energa document, presence registry and the collab update log.
 * <p>
 * energa is not thread-safe. Every access to {@link #document()}, {@link #presence()} and the
 * update log must happen while holding {@link #lock()}. The lock lives exactly as long as the document.
 */
public final class LiveDocument {

    /** How many past updates are kept so that reconnecting clients can catch up without a full reload. */
    static final int MAX_LOG_SIZE = 10_000;

    private final DocumentInfo info;
    private final Document document;
    private final PresenceRegistry presence;
    private final ReentrantLock lock = new ReentrantLock();

    /** Accepted updates as sent to clients ({clientID, changes}); the last entry has version {@code version - 1}. */
    private final Deque<JsonNode> log = new ArrayDeque<>();
    private long version = 0;

    public LiveDocument(DocumentInfo info, Document document, PresenceRegistry presence) {
        this.info = info;
        this.document = document;
        this.presence = presence;
    }

    public DocumentInfo info() {
        return info;
    }

    public Document document() {
        return document;
    }

    public PresenceRegistry presence() {
        return presence;
    }

    public ReentrantLock lock() {
        return lock;
    }

    /** Number of updates accepted so far. */
    public long version() {
        return version;
    }

    /** Records an accepted update and advances the version by one. */
    public void appendUpdate(JsonNode update) {
        log.addLast(update);
        if (log.size() > MAX_LOG_SIZE) log.removeFirst();
        version++;
    }

    /**
     * Updates after {@code since}, or empty if they are no longer (or never were) in the log.
     * An empty list inside the Optional means the client is up to date.
     */
    public Optional<List<JsonNode>> updatesSince(long since) {
        long oldestAvailable = version - log.size();
        if (since < oldestAvailable || since > version) return Optional.empty();

        List<JsonNode> result = new ArrayList<>((int) (version - since));
        long v = oldestAvailable;
        for (JsonNode update : log) {
            if (v >= since) result.add(update);
            v++;
        }
        return Optional.of(result);
    }
}
