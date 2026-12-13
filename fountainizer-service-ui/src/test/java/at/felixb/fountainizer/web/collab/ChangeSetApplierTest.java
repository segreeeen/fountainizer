package at.felixb.fountainizer.web.collab;

import at.felixb.energa.crdt.api.Document;
import at.felixb.fountainizer.web.collab.ChangeSetApplier.InvalidChangeSetException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ChangeSetApplierTest {

    private final ObjectMapper om = new ObjectMapper();

    private JsonNode json(String s) throws Exception {
        return om.readTree(s.replace('\'', '"'));
    }

    private Document docWith(String text) throws Exception {
        Document doc = Document.create();
        if (!text.isEmpty()) ChangeSetApplier.apply(doc, om.createArrayNode().add(om.createArrayNode().add(0).add(text)));
        return doc;
    }

    @Test
    void insertIntoEmptyDocument() throws Exception {
        Document doc = docWith("");
        ChangeSetApplier.apply(doc, json("[[0, 'Hello']]"));
        assertEquals("Hello", doc.render());
    }

    @Test
    void multiLineInsertIsJoinedWithNewlines() throws Exception {
        Document doc = docWith("");
        ChangeSetApplier.apply(doc, json("[[0, 'INT. HOUSE', '', 'BOB']]"));
        assertEquals("INT. HOUSE\n\nBOB", doc.render());
    }

    @Test
    void insertDeleteAndReplace() throws Exception {
        Document doc = docWith("Hello World");
        ChangeSetApplier.apply(doc, json("[5, [0, ','], 6]"));
        assertEquals("Hello, World", doc.render());
        ChangeSetApplier.apply(doc, json("[7, [5, 'there']]"));
        assertEquals("Hello, there", doc.render());
        ChangeSetApplier.apply(doc, json("[[7], 5]"));
        assertEquals("there", doc.render());
    }

    @Test
    void severalChangesInOneSetUseOldDocumentCoordinates() throws Exception {
        Document doc = docWith("abcd");
        ChangeSetApplier.apply(doc, json("[[0, 'X'], 2, [1], 1, [0, 'Y']]"));
        assertEquals("XabdY", doc.render());
    }

    @Test
    void insertsAfterDeletionsLandAtTheVisiblePosition() throws Exception {
        // energa's position based InsertOp counts deleted nodes; the applier must not.
        Document doc = docWith("abcdef");
        ChangeSetApplier.apply(doc, json("[1, [3], 2]"));
        assertEquals("aef", doc.render());
        ChangeSetApplier.apply(doc, json("[2, [0, 'X'], 1]"));
        assertEquals("aeXf", doc.render());
        ChangeSetApplier.apply(doc, json("[4, [0, '!']]"));
        assertEquals("aeXf!", doc.render());
        ChangeSetApplier.apply(doc, json("[1, [0, '-'], 4]"));
        assertEquals("a-eXf!", doc.render());
        ChangeSetApplier.apply(doc, json("[[0, '>'], 6]"));
        assertEquals(">a-eXf!", doc.render());
    }

    @Test
    void replacementDirectlyAfterAnotherReplacement() throws Exception {
        Document doc = docWith("abcdef");
        ChangeSetApplier.apply(doc, json("[2, [2, 'Y'], [0, 'Z'], 2]"));
        assertEquals("abYZef", doc.render());
    }

    @Test
    void longRandomEditSequenceMatchesPlainStringModel() throws Exception {
        java.util.Random random = new java.util.Random(42);
        Document doc = docWith("");
        StringBuilder model = new StringBuilder();

        for (int round = 0; round < 2000; round++) {
            int len = model.length();
            int from = random.nextInt(len + 1);
            int delete = len == from ? 0 : random.nextInt(Math.min(4, len - from) + 1);
            String insert = random.nextInt(3) == 0 ? "" : String.valueOf((char) ('a' + random.nextInt(26)));
            if (delete == 0 && insert.isEmpty()) insert = "x";

            var changes = om.createArrayNode();
            if (from > 0) changes.add(from);
            var replace = om.createArrayNode().add(delete);
            if (!insert.isEmpty()) replace.add(insert);
            changes.add(replace);
            if (len - from - delete > 0) changes.add(len - from - delete);

            ChangeSetApplier.apply(doc, changes);
            model.replace(from, from + delete, insert);
            assertEquals(model.toString(), doc.render(), "after round " + round);
        }
    }

    @Test
    void validateReturnsNewLength() throws Exception {
        assertEquals(12, ChangeSetApplier.validate(json("[5, [0, ','], 6]"), 11));
        assertEquals(3, ChangeSetApplier.validate(json("[[2, 'a', 'b']]"), 2));
    }

    @Test
    void rejectsChangeSetsThatDoNotFitTheDocument() throws Exception {
        Document doc = docWith("abc");
        assertThrows(InvalidChangeSetException.class, () -> ChangeSetApplier.apply(doc, json("[2]")));
        assertThrows(InvalidChangeSetException.class, () -> ChangeSetApplier.apply(doc, json("[4]")));
        assertThrows(InvalidChangeSetException.class, () -> ChangeSetApplier.apply(doc, json("[[5, 'x']]")));
        assertEquals("abc", doc.render());
    }

    @Test
    void rejectsMalformedInput() {
        assertThrows(InvalidChangeSetException.class, () -> ChangeSetApplier.validate(null, 0));
        assertThrows(InvalidChangeSetException.class, () -> ChangeSetApplier.validate(json("{}"), 0));
        assertThrows(InvalidChangeSetException.class, () -> ChangeSetApplier.validate(json("['x']"), 0));
        assertThrows(InvalidChangeSetException.class, () -> ChangeSetApplier.validate(json("[-1]"), 0));
        assertThrows(InvalidChangeSetException.class, () -> ChangeSetApplier.validate(json("[[0, 1]]"), 0));
        assertThrows(InvalidChangeSetException.class, () -> ChangeSetApplier.validate(json("[[]]"), 0));
    }

    @Test
    void mapPosThroughInsertDeleteAndReplace() throws Exception {
        JsonNode insertAt2 = json("[2, [0, 'XY'], 3]");      // abcde -> abXYcde
        assertEquals(1, ChangeSetApplier.mapPos(insertAt2, 1, 1));
        assertEquals(2, ChangeSetApplier.mapPos(insertAt2, 2, -1));
        assertEquals(4, ChangeSetApplier.mapPos(insertAt2, 2, 1));
        assertEquals(6, ChangeSetApplier.mapPos(insertAt2, 4, 1));
        assertEquals(7, ChangeSetApplier.mapPos(insertAt2, 5, 1));

        JsonNode deleteBc = json("[1, [2], 2]");             // abcde -> ade
        assertEquals(1, ChangeSetApplier.mapPos(deleteBc, 2, 1));
        assertEquals(1, ChangeSetApplier.mapPos(deleteBc, 3, 1));
        assertEquals(2, ChangeSetApplier.mapPos(deleteBc, 4, 1));

        JsonNode multiLine = json("[[0, 'a', 'b']]");        // "" -> "a\nb"
        assertEquals(3, ChangeSetApplier.mapPos(multiLine, 0, 1));
    }
}
