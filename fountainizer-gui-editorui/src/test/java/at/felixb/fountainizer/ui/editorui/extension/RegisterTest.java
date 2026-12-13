package at.felixb.fountainizer.ui.editorui.extension;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RegisterTest {

    private final AtomicInteger changes = new AtomicInteger();
    private final Register<String> register = new Register<>(changes::incrementAndGet);

    @Test
    void theEditorsBlockComesFirstAndPluginsFollowInTheOrderTheyCame() {
        register.add(Origin.plugin("b"), "b1");
        register.add(Origin.EDITOR, "e1");
        register.add(Origin.plugin("a"), "a1");
        register.add(Origin.plugin("b"), "b2");
        register.add(Origin.EDITOR, "e2");

        assertEquals(List.of(List.of("e1", "e2"), List.of("b1", "b2"), List.of("a1")), register.blocks());
        assertEquals(List.of("e1", "e2", "b1", "b2", "a1"), register.items());
        assertEquals(5, changes.get());
    }

    @Test
    void closingTakesTheEntryAwayOnce() {
        register.add(Origin.EDITOR, "same");
        Registration second = register.add(Origin.EDITOR, "same");
        register.add(Origin.EDITOR, "other");

        second.close();
        second.close();

        assertEquals(List.of("same", "other"), register.items());
        assertEquals(4, changes.get());
    }

    @Test
    void aBlockWithoutEntriesIsGone() {
        Registration only = register.add(Origin.plugin("a"), "a1");
        only.close();

        assertTrue(register.isEmpty());
        assertEquals(List.of(), register.blocks());
    }
}
