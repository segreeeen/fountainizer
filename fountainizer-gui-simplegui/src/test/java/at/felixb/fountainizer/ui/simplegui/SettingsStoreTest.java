package at.felixb.fountainizer.ui.simplegui;

import at.felixb.fountainizer.core.api.Options;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;
import java.util.prefs.Preferences;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class SettingsStoreTest {
    private Preferences node;
    private SettingsStore store;

    @BeforeEach
    void setUp() {
        node = Preferences.userRoot().node("fountainizer-test-" + UUID.randomUUID());
        store = new SettingsStore(node);
    }

    @AfterEach
    void tearDown() throws Exception {
        node.removeNode();
    }

    @Test
    void emptyStoreGivesDefaults() {
        assertEquals(GuiSettings.defaults(), store.load());
    }

    @Test
    void savedSettingsAreLoadedAgain() {
        GuiSettings s = new GuiSettings(false, true, false, false, Options.SortMode.BY_TAKE_COUNT, false, false,
                false, "");
        store.save(s);
        assertEquals(s, new SettingsStore(node).load());
    }

    @Test
    void highlightedCharacterIsNotKept() {
        // it belongs to one script; the list is empty until a script is loaded
        store.save(new GuiSettings(true, false, true, true, Options.SortMode.BY_NAME, true, true, true, "McCLANE"));
        GuiSettings loaded = new SettingsStore(node).load();
        assertFalse(loaded.highlight());
        assertEquals("", loaded.highlightCharacter());
    }

    @Test
    void unknownSortModeFallsBackToByName() {
        node.put("sort", "SOMETHING_OLD");
        assertEquals(Options.SortMode.BY_NAME, store.load().sort());
    }

    @Test
    void lastDirectoryOnlyIfItStillExists(@TempDir Path dir) {
        store.setLastDirectory(dir);
        assertEquals(Optional.of(dir.toAbsolutePath()), store.lastDirectory());
        store.setLastDirectory(dir.resolve("gone"));
        assertEquals(Optional.empty(), store.lastDirectory());
    }
}
