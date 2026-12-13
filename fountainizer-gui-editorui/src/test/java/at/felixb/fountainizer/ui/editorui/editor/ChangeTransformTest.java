package at.felixb.fountainizer.ui.editorui.editor;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ChangeTransformTest {

    private static Splice insert(int at, String text) {
        return new Splice(at, 0, text);
    }

    private static Splice remove(int from, int length) {
        return new Splice(from, length, "");
    }

    /** Makes the changes one after the other on {@code text}. */
    private static String make(String text, List<Splice> changes) {
        StringBuilder made = new StringBuilder(text);
        changes.forEach(change -> made.replace(change.from(), change.end(), change.inserted()));
        return made.toString();
    }

    /** Both orders give the same text. */
    private static String both(String text, List<Splice> a, List<Splice> b) {
        ChangeTransform.Both moved = ChangeTransform.transform(a, b, true);
        String aThenB = make(make(text, a), moved.second());
        String bThenA = make(make(text, b), moved.first());
        assertEquals(aThenB, bThenA);
        return aThenB;
    }

    @Test
    void insertionsAtDifferentPlaces() {
        assertEquals("XAnna geht.Y", both("Anna geht.", List.of(insert(0, "X")), List.of(insert(10, "Y"))));
    }

    @Test
    void insertionsAtTheSamePlaceGoInOrder() {
        assertEquals("ab", both("", List.of(insert(0, "a")), List.of(insert(0, "b"))));
    }

    @Test
    void removalsThatOverlapRemoveOnce() {
        assertEquals("Aab", both("Anna geht ab", List.of(remove(1, 6)), List.of(remove(4, 6))));
    }

    @Test
    void textInsertedRightAtTheEdgeOfARemovalStays() {
        assertEquals("XY", both("XabcY", List.of(remove(1, 3)), List.of(insert(1, ""))));
        assertEquals("X-Y", both("XabcY", List.of(remove(1, 3)), List.of(insert(4, "-"))));
        assertEquals("X-Y", both("XabcY", List.of(remove(1, 3)), List.of(insert(1, "-"))));
    }

    @Test
    void textInsertedInsideARemovalStays() {
        assertEquals("X-Y", both("XabcY", List.of(remove(1, 3)), List.of(insert(2, "-"))));
        assertEquals("X-Y", both("XabcY", List.of(insert(2, "-")), List.of(remove(1, 3))));
        assertEquals("X1-Y", both("XabcY", List.of(new Splice(1, 3, "1")), List.of(new Splice(2, 1, "-"))));
    }

    @Test
    void replacementsOfTheSameTextKeepBothInOrder() {
        assertEquals("XabY", both("XoldY", List.of(new Splice(1, 3, "a")), List.of(new Splice(1, 3, "b"))));
        assertEquals("XabY", both("XoldY", List.of(new Splice(1, 3, "a")), List.of(new Splice(1, 1, "b"))));
    }

    @Test
    void anInsertionGoesBeforeAReplacementAtTheSamePlace() {
        assertEquals("XnewY", both("XoldY", List.of(insert(1, "n")), List.of(new Splice(1, 3, "ew"))));
        assertEquals("XnewY", both("XoldY", List.of(new Splice(1, 3, "ew")), List.of(insert(1, "n"))));
    }

    @Test
    void severalChangesOnEachSide() {
        String text = "Anna und Bert";
        List<Splice> a = List.of(new Splice(9, 4, "Carl"), new Splice(0, 4, "Dora"));
        List<Splice> b = List.of(insert(13, "."), insert(0, "Heute: "));
        assertEquals("Heute: Dora und Carl.", both(text, a, b));
    }

    @Test
    void removedTextIsTakenFromTheText() {
        assertEquals(List.of(new TextChange(0, "An", "X"), new TextChange(1, "na", "")),
                ChangeTransform.withRemovedText(List.of(new Splice(0, 2, "X"), new Splice(1, 2, "")), "Anna"));
    }

    /** Random changes on a text of its length, one after the other. */
    private static List<Splice> randomChanges(Random random, int length) {
        List<Splice> changes = new ArrayList<>();
        int count = 1 + random.nextInt(3);
        for (int i = 0; i < count; i++) {
            int from = random.nextInt(length + 1);
            int removed = random.nextInt(4) == 0 ? 0 : random.nextInt(Math.min(5, length - from) + 1);
            String inserted = random.nextInt(3) == 0 ? "" : "abcdefgh".substring(0, 1 + random.nextInt(4));
            changes.add(new Splice(from, removed, inserted));
            length += inserted.length() - removed;
        }
        return changes;
    }

    @Test
    void bothOrdersAlwaysGiveTheSameText() {
        Random random = new Random(4711);
        for (int round = 0; round < 20_000; round++) {
            String text = "0123456789".substring(0, random.nextInt(11));
            List<Splice> a = randomChanges(random, text.length());
            List<Splice> b = randomChanges(random, text.length());
            boolean aFirst = random.nextBoolean();
            ChangeTransform.Both moved = ChangeTransform.transform(a, b, aFirst);
            assertEquals(make(make(text, a), moved.second()), make(make(text, b), moved.first()),
                    () -> text + " a=" + a + " b=" + b + " aFirst=" + aFirst);
        }
    }
}
