package at.felixb.fountainizer.web.collab;

import at.felixb.energa.crdt.api.Document;
import at.felixb.energa.crdt.model.DocumentImpl;
import at.felixb.energa.crdt.model.NodeId;
import at.felixb.energa.crdt.model.NodeImpl;
import at.felixb.energa.crdt.ops.CrdtDeleteOp;
import at.felixb.energa.crdt.ops.CrdtInsertOp;
import at.felixb.energa.crdt.ops.CrdtOperation;
import com.fasterxml.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.List;

/**
 * Applies a CodeMirror 6 {@code ChangeSet} in its JSON form ({@code ChangeSet.toJSON()}) to an energa document.
 * <p>
 * The JSON walks the whole old document from start to end. Each element is either
 * <ul>
 *     <li>a number {@code n}: keep the next {@code n} characters, or</li>
 *     <li>an array {@code [n, line1, line2, ...]}: replace the next {@code n} characters with the lines joined
 *     by {@code "\n"} ({@code [n]} alone is a pure deletion).</li>
 * </ul>
 * Positions are UTF-16 code units on both sides (CodeMirror and Java {@code char}).
 * <p>
 * The CRDT operations are built directly from one snapshot of the visible nodes instead of going through
 * energa's position based {@code InsertOp}: its {@code findNodeByPosition} also counts deleted nodes, so
 * inserts after a deletion would land too far left. Anchoring every change to the node it follows in the
 * old document is also exactly what an RGA expects.
 */
public final class ChangeSetApplier {

    private ChangeSetApplier() {
    }

    /** A change set that does not fit the document or is malformed. */
    public static class InvalidChangeSetException extends Exception {
        public InvalidChangeSetException(String message) {
            super(message);
        }
    }

    /** One replacement in old-document coordinates. */
    private record Replacement(int from, int deleteLength, String insert) {
    }

    private record Parsed(List<Replacement> replacements, int newLength) {
    }

    /**
     * Checks that {@code changes} is well-formed and spans exactly {@code docLength} characters.
     *
     * @return the document length after the change
     */
    public static int validate(JsonNode changes, int docLength) throws InvalidChangeSetException {
        return parse(changes, docLength).newLength();
    }

    /** Validates and applies the change set. Nothing is applied if it is invalid. */
    public static void apply(Document document, JsonNode changes) throws InvalidChangeSetException {
        DocumentImpl doc = (DocumentImpl) document;
        List<NodeImpl> visible = doc.getActiveOnlyLinearOrder();
        Parsed parsed = parse(changes, visible.size());

        List<CrdtOperation> ops = new ArrayList<>();
        for (Replacement r : parsed.replacements()) {
            for (int i = r.from(); i < r.from() + r.deleteLength(); i++) {
                ops.add(new CrdtDeleteOp(visible.get(i).getNodeId()));
            }

            // Insert after the character that precedes the replaced range in the old document.
            NodeId previous = (r.from() == 0 ? doc.getRoot() : visible.get(r.from() - 1)).getNodeId();
            for (int i = 0; i < r.insert().length(); i++) {
                NodeId id = new NodeId(doc.getSiteId(), doc.getNextNodeNr());
                ops.add(new CrdtInsertOp(previous, id, r.insert().charAt(i)));
                previous = id;
            }
        }

        ops.forEach(doc::apply);
    }

    /**
     * Maps a position in the old document through a (valid) change set to the new document.
     * Positions inside a replaced range end up before ({@code assoc < 0}) or after ({@code assoc > 0})
     * the inserted text; the same applies to an insertion exactly at {@code pos}.
     */
    public static int mapPos(JsonNode changes, int pos, int assoc) {
        int oldPos = 0;
        int newPos = 0;
        for (JsonNode element : changes) {
            if (element.isInt()) {
                int keep = element.intValue();
                if (pos < oldPos + keep) return newPos + (pos - oldPos);
                oldPos += keep;
                newPos += keep;
            } else {
                int delete = element.get(0).intValue();
                int insertLength = 0;
                for (int i = 1; i < element.size(); i++) {
                    insertLength += element.get(i).textValue().length() + (i > 1 ? 1 : 0);
                }
                if (pos <= oldPos + delete) {
                    return assoc < 0 ? newPos : newPos + insertLength;
                }
                oldPos += delete;
                newPos += insertLength;
            }
        }
        return newPos + (pos - oldPos);
    }

    private static Parsed parse(JsonNode changes, int docLength) throws InvalidChangeSetException {
        if (changes == null || !changes.isArray()) {
            throw new InvalidChangeSetException("changes must be an array");
        }

        List<Replacement> replacements = new ArrayList<>();
        long oldPos = 0;
        long newLength = 0;

        for (JsonNode element : changes) {
            if (element.isInt()) {
                int keep = element.intValue();
                if (keep < 0) throw new InvalidChangeSetException("negative retain length");
                oldPos += keep;
                newLength += keep;
            } else if (element.isArray() && !element.isEmpty() && element.get(0).isInt()) {
                int delete = element.get(0).intValue();
                if (delete < 0) throw new InvalidChangeSetException("negative delete length");

                StringBuilder insert = new StringBuilder();
                for (int i = 1; i < element.size(); i++) {
                    JsonNode line = element.get(i);
                    if (!line.isTextual()) throw new InvalidChangeSetException("inserted lines must be strings");
                    if (i > 1) insert.append('\n');
                    insert.append(line.textValue());
                }

                replacements.add(new Replacement((int) oldPos, delete, insert.toString()));
                oldPos += delete;
                newLength += insert.length();
            } else {
                throw new InvalidChangeSetException("unexpected element: " + element);
            }

            if (oldPos > docLength) {
                throw new InvalidChangeSetException("change set is longer than the document (" + docLength + ")");
            }
        }

        if (oldPos != docLength) {
            throw new InvalidChangeSetException("change set spans " + oldPos + " characters, document has " + docLength);
        }
        if (newLength > Integer.MAX_VALUE) {
            throw new InvalidChangeSetException("resulting document too large");
        }
        return new Parsed(replacements, (int) newLength);
    }
}
