package at.felixb.fountainizer.ui.editorui.editor;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChangeHistoryTest {

    private static ChangeSet step(long version, TextChange... changes) {
        return new ChangeSet(version, List.of(changes), ChangeOrigin.TYPED, Optional.empty());
    }

    private static TextChange insert(int at, String text) {
        return new TextChange(at, "", text);
    }

    private static TextChange remove(int from, int length) {
        return new TextChange(from, "-".repeat(length), "");
    }

    @Test
    void aPositionMovesWithWhatIsInsertedOrRemovedBeforeIt() {
        assertEquals(3, ChangeHistory.map(3, insert(5, "xx"), Gravity.LEFT));
        assertEquals(7, ChangeHistory.map(5, insert(2, "xx"), Gravity.LEFT));
        assertEquals(3, ChangeHistory.map(5, remove(1, 2), Gravity.LEFT));
    }

    @Test
    void gravitySaysWhereTextInsertedExactlyThereGoes() {
        assertEquals(4, ChangeHistory.map(4, insert(4, "abc"), Gravity.LEFT));
        assertEquals(7, ChangeHistory.map(4, insert(4, "abc"), Gravity.RIGHT));
    }

    @Test
    void aPositionInRemovedTextIsWhereTheRemovalWas() {
        assertEquals(2, ChangeHistory.map(4, remove(2, 5), Gravity.LEFT));
        assertEquals(2, ChangeHistory.map(4, remove(2, 5), Gravity.RIGHT));
        // replaced: LEFT before the new text, RIGHT behind it
        assertEquals(2, ChangeHistory.map(4, new TextChange(2, "abcde", "xy"), Gravity.LEFT));
        assertEquals(4, ChangeHistory.map(4, new TextChange(2, "abcde", "xy"), Gravity.RIGHT));
    }

    @Test
    void positionsOfAnOlderVersionGoThroughEveryStepSince() {
        ChangeHistory history = new ChangeHistory(0, 0);
        history.hold(this, 0);
        history.add(step(1, insert(0, "ab")));
        history.add(step(2, remove(5, 1), insert(0, "c")));
        assertEquals(OptionalInt.of(6), history.map(3, 0, Gravity.LEFT)); // +2, then +1
        assertEquals(OptionalInt.of(4), history.map(3, 1, Gravity.LEFT));
        assertEquals(OptionalInt.of(3), history.map(3, 2, Gravity.LEFT));
    }

    @Test
    void stepsAreKeptOnlyAsLongAsAHolderNeedsThem() {
        ChangeHistory history = new ChangeHistory(0, 0);
        history.add(step(1, insert(0, "a")));
        assertEquals(1, history.oldest()); // nobody holds: nothing kept
        assertTrue(history.map(0, 0, Gravity.LEFT).isEmpty());

        Object plugin = new Object();
        history.hold(plugin, 1);
        history.add(step(2, insert(0, "b")));
        history.add(step(3, insert(0, "c")));
        assertEquals(1, history.oldest());
        assertEquals(2, history.since(1).orElseThrow().size());

        history.hold(plugin, 2);
        assertEquals(2, history.oldest());
        history.hold(plugin, 1); // not taken back
        assertEquals(2, history.oldest());

        history.release(plugin);
        assertEquals(3, history.oldest());
    }

    @Test
    void theLatestStepsAreKeptWithoutHolders() {
        ChangeHistory history = new ChangeHistory(0, 2);
        for (long version = 1; version <= 5; version++) {
            history.add(step(version, insert(0, "a")));
        }
        assertEquals(3, history.oldest());
        assertEquals(OptionalInt.of(2), history.map(0, 3, Gravity.RIGHT));
    }

    @Test
    void versionsCountOneUp() {
        ChangeHistory history = new ChangeHistory(4, 0);
        assertThrows(IllegalArgumentException.class, () -> history.add(step(6, insert(0, "a"))));
        history.add(step(5, insert(0, "a")));
        assertEquals(5, history.version());
    }
}
