package at.hsol.fountainizer.web.domain;

import at.felixb.energa.crdt.Document;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;

public final class DocumentInfo {
    private final UUID id;
    private final String documentName;
    private final String ownerName;
    private final Instant createdAt;
    private final Function<UUID, Document> documentCreator;

    public DocumentInfo(
            UUID id,
            String documentName,
            String ownerName,
            Instant createdAt,
            Function<UUID, Document> documentCreator
    ) {
        this.id = id;
        this.documentName = documentName;
        this.ownerName = ownerName;
        this.createdAt = createdAt;
        this.documentCreator = documentCreator;
    }

    public Document getDocument() {
        return documentCreator.apply(id);
    }

    public UUID id() {
        return id;
    }

    public String documentName() {
        return documentName;
    }

    public String ownerName() {
        return ownerName;
    }

    public Instant createdAt() {
        return createdAt;
    }

    @Override
    public boolean equals(Object obj) {
        if (obj == this) return true;
        if (obj == null || obj.getClass() != this.getClass()) return false;
        var that = (DocumentInfo) obj;
        return Objects.equals(this.id, that.id) &&
                Objects.equals(this.documentName, that.documentName) &&
                Objects.equals(this.ownerName, that.ownerName) &&
                Objects.equals(this.createdAt, that.createdAt);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, documentName, ownerName, createdAt);
    }

    @Override
    public String toString() {
        return "DocumentInfo[" +
                "id=" + id + ", " +
                "documentName=" + documentName + ", " +
                "ownerName=" + ownerName + ", " +
                "createdAt=" + createdAt + ']';
    }
}