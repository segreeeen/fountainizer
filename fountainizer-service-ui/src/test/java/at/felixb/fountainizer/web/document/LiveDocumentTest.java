package at.felixb.fountainizer.web.document;

import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LiveDocumentTest {

    private final LiveDocument doc = new DocumentStore().create("t", "o");

    private void append(int n) {
        for (int i = 0; i < n; i++) doc.appendUpdate(JsonNodeFactory.instance.numberNode(doc.version()));
    }

    @Test
    void updatesSinceReturnsMissedUpdatesInOrder() {
        append(5);
        assertEquals(5, doc.version());
        assertEquals(Optional.of(List.of()), doc.updatesSince(5));
        assertEquals(List.of(3L, 4L), doc.updatesSince(3).orElseThrow().stream().map(n -> n.asLong()).toList());
        assertEquals(5, doc.updatesSince(0).orElseThrow().size());
    }

    @Test
    void updatesSinceIsEmptyForUnknownVersions() {
        append(2);
        assertTrue(doc.updatesSince(3).isEmpty());
        assertTrue(doc.updatesSince(-1).isEmpty());
    }

    @Test
    void oldUpdatesAreDroppedFromTheLog() {
        append(LiveDocument.MAX_LOG_SIZE + 10);
        assertTrue(doc.updatesSince(5).isEmpty());
        assertEquals(10, doc.updatesSince(LiveDocument.MAX_LOG_SIZE).orElseThrow().size());
        assertEquals(List.of((long) LiveDocument.MAX_LOG_SIZE + 9),
                doc.updatesSince(LiveDocument.MAX_LOG_SIZE + 9).orElseThrow().stream().map(n -> n.asLong()).toList());
    }
}
