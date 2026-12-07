package at.hsol.fountainizer.ui.editorui;

import javafx.scene.input.KeyCombination;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Shortcuts of the actions (spec, 4.13): defaults, changes, the settings file. */
class ShortcutsTest {

    @TempDir
    Path directory;

    private static KeyCombination keys(String name) {
        return KeyCombination.valueOf(name);
    }

    @Test
    void defaultsAreTheShortcutsOfTheActions() {
        Shortcuts defaults = Shortcuts.defaults();
        assertTrue(Shortcuts.same(keys("Shortcut+S"), defaults.of(EditorAction.SAVE)));
        assertTrue(Shortcuts.same(keys("Shortcut+B"), defaults.of(EditorAction.BOLD)));
        assertTrue(Shortcuts.same(keys("Ctrl+Space"), defaults.of(EditorAction.COMPLETE_NAME)));
        assertNull(defaults.of(EditorAction.PAGE_BREAK));
        for (EditorAction action : EditorAction.values()) {
            assertTrue(defaults.isDefault(action), action.name());
        }
    }

    @Test
    void noTwoActionsShareADefault() {
        Shortcuts defaults = Shortcuts.defaults();
        for (EditorAction action : EditorAction.values()) {
            KeyCombination shortcut = defaults.of(action);
            if (shortcut != null) {
                assertEquals(Optional.empty(), defaults.actionWith(shortcut, action), action.name());
                assertFalse(Shortcuts.isReserved(shortcut), action.name());
            }
        }
    }

    @Test
    void changesAndDefaults() {
        Shortcuts changed = Shortcuts.defaults()
                .with(EditorAction.PAGE_BREAK, keys("Shortcut+Enter"))
                .with(EditorAction.BOLD, null);
        assertTrue(Shortcuts.same(keys("Shortcut+Enter"), changed.of(EditorAction.PAGE_BREAK)));
        assertNull(changed.of(EditorAction.BOLD));
        assertFalse(changed.isDefault(EditorAction.PAGE_BREAK));
        assertFalse(changed.isDefault(EditorAction.BOLD));
        assertTrue(changed.withDefault(EditorAction.BOLD).isDefault(EditorAction.BOLD));
        assertNull(changed.withDefault(EditorAction.PAGE_BREAK).of(EditorAction.PAGE_BREAK));
    }

    @Test
    void findsTheActionThatHasAShortcut() {
        Shortcuts shortcuts = Shortcuts.defaults();
        assertEquals(Optional.of(EditorAction.ITALIC), shortcuts.actionWith(keys("Shortcut+I"), EditorAction.BOLD));
        assertEquals(Optional.empty(), shortcuts.actionWith(keys("Shortcut+I"), EditorAction.ITALIC));
        assertEquals(Optional.empty(), shortcuts.actionWith(keys("Shortcut+Shift+I"), EditorAction.BOLD));
    }

    @Test
    void theShortcutKeyIsCtrlOrMetaOfThePlatform() {
        boolean mac = System.getProperty("os.name", "").toLowerCase().startsWith("mac");
        assertEquals(!mac, Shortcuts.same(keys("Shortcut+B"), keys("Ctrl+B")));
        assertEquals(mac, Shortcuts.same(keys("Shortcut+B"), keys("Meta+B")));
        assertFalse(Shortcuts.same(keys("Shortcut+B"), keys("Shortcut+Shift+B")));
        assertTrue(Shortcuts.isReserved(keys(mac ? "Meta+C" : "Ctrl+C")));
        assertFalse(Shortcuts.isReserved(keys("Shortcut+Shift+C")));
    }

    @Test
    void defaultsWithoutAFile() {
        Shortcuts loaded = Shortcuts.load(directory.resolve("settings.properties"));
        for (EditorAction action : EditorAction.values()) {
            assertTrue(loaded.isDefault(action), action.name());
        }
    }

    @Test
    void valuesFromTheFileAndDefaultsForTheRest() throws IOException {
        Path file = Files.writeString(directory.resolve("settings.properties"), """
                shortcut.pageBreak=Shortcut+Enter
                shortcut.bold=none
                shortcut.italic=no such keys+++
                """);
        Shortcuts loaded = Shortcuts.load(file);
        assertTrue(Shortcuts.same(keys("Shortcut+Enter"), loaded.of(EditorAction.PAGE_BREAK)));
        assertNull(loaded.of(EditorAction.BOLD));
        assertTrue(loaded.isDefault(EditorAction.ITALIC)); // not readable: the default
        assertTrue(loaded.isDefault(EditorAction.SAVE));
    }

    @Test
    void savedAndLoadedAgain() throws IOException {
        Path file = Files.writeString(directory.resolve("settings.properties"), "editor.screenplayLayout=false\n");
        Shortcuts changed = Shortcuts.defaults()
                .with(EditorAction.CHARACTER, keys("Alt+C"))
                .with(EditorAction.QUIT, null);
        changed.save(file);

        Shortcuts loaded = Shortcuts.load(file);
        for (EditorAction action : EditorAction.values()) {
            KeyCombination expected = changed.of(action);
            KeyCombination actual = loaded.of(action);
            assertTrue(expected == null ? actual == null : actual != null && Shortcuts.same(expected, actual),
                    action.name());
        }
        Properties properties = SettingsFile.read(file);
        assertEquals("false", properties.getProperty("editor.screenplayLayout")); // other settings stay
        assertEquals("none", properties.getProperty("shortcut.quit"));
    }
}
