package at.felixb.fountainizer.web.document;

import java.time.Instant;
import java.util.UUID;

/** Immutable metadata of a document. */
public record DocumentInfo(UUID id, String name, String owner, Instant createdAt) {
}
