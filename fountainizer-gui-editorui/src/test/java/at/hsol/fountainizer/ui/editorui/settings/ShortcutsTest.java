package at.hsol.fountainizer.ui.editorui.settings;

import at.hsol.fountainizer.ui.editorui.common.Messages;
import at.hsol.fountainizer.ui.editorui.settings.EditorAction;
import at.hsol.fountainizer.ui.editorui.settings.SettingsFile;
import at.hsol.fountainizer.ui.editorui.settings.Shortcuts;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Properties;
import java.util.ResourceBundle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
        assertTrue(Shortcuts.same(keys("Shortcut+S"), defaults.of(EditorAction.SAVE).orElseThrow()));
        assertTrue(Shortcuts.same(keys("Shortcut+B"), defaults.of(EditorAction.BOLD).orElseThrow()));
        assertTrue(Shortcuts.same(keys("Ctrl+Space"), defaults.of(EditorAction.COMPLETE_NAME).orElseThrow()));
        assertEquals(Optional.empty(), defaults.of(EditorAction.PAGE_BREAK));
        for (EditorAction action : EditorAction.values()) {
            assertTrue(defaults.isDefault(action), action.name());
        }
    }

    @Test
    void noTwoActionsShareADefault() {
        Shortcuts defaults = Shortcuts.defaults();
        for (EditorAction action : EditorAction.values()) {
            defaults.of(action).ifPresent(shortcut -> {
                assertEquals(Optional.empty(), defaults.actionWith(shortcut, action), action.name());
                assertFalse(Shortcuts.isReserved(shortcut), action.name());
            });
        }
    }

    @Test
    void changesAndDefaults() {
        Shortcuts changed = Shortcuts.defaults()
                .with(EditorAction.PAGE_BREAK, keys("Shortcut+Enter"))
                .with(EditorAction.BOLD, null);
        assertTrue(Shortcuts.same(keys("Shortcut+Enter"), changed.of(EditorAction.PAGE_BREAK).orElseThrow()));
        assertEquals(Optional.empty(), changed.of(EditorAction.BOLD));
        assertFalse(changed.isDefault(EditorAction.PAGE_BREAK));
        assertFalse(changed.isDefault(EditorAction.BOLD));
        assertTrue(changed.withDefault(EditorAction.BOLD).isDefault(EditorAction.BOLD));
        assertEquals(Optional.empty(), changed.withDefault(EditorAction.PAGE_BREAK).of(EditorAction.PAGE_BREAK));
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
        assertTrue(Shortcuts.same(keys("Shortcut+Enter"), loaded.of(EditorAction.PAGE_BREAK).orElseThrow()));
        assertEquals(Optional.empty(), loaded.of(EditorAction.BOLD));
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
            Optional<KeyCombination> expected = changed.of(action);
            Optional<KeyCombination> actual = loaded.of(action);
            assertTrue(expected.isEmpty() ? actual.isEmpty()
                    : actual.filter(keys -> Shortcuts.same(expected.get(), keys)).isPresent(), action.name());
        }
        Properties properties = SettingsFile.read(file);
        assertEquals("false", properties.getProperty("editor.screenplayLayout")); // other settings stay
        assertEquals("none", properties.getProperty("shortcut.quit"));
    }

    private static KeyEvent pressed(KeyCode code, boolean shift, boolean control) {
        return new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, shift, control, false, false);
    }

    @Test
    void lineBreaksAreEnterAndShiftEnter() {
        Shortcuts defaults = Shortcuts.defaults();

        assertTrue(defaults.of(EditorAction.NEW_ELEMENT).orElseThrow().match(pressed(KeyCode.ENTER, false, false)));
        assertFalse(defaults.of(EditorAction.NEW_ELEMENT).orElseThrow().match(pressed(KeyCode.ENTER, true, false)));
        assertTrue(defaults.of(EditorAction.NEW_LINE).orElseThrow().match(pressed(KeyCode.ENTER, true, false)));
        assertFalse(defaults.of(EditorAction.NEW_LINE).orElseThrow().match(pressed(KeyCode.ENTER, false, false)));
        assertFalse(defaults.of(EditorAction.NEW_ELEMENT).orElseThrow().match(pressed(KeyCode.ENTER, false, true)),
                "Ctrl+Enter is another action");
    }

    @Test
    void enterAloneIsRecordedOnlyForLineBreaks() {
        assertEquals(Optional.of(keys("Enter")).map(KeyCombination::getName),
                Shortcuts.recorded(pressed(KeyCode.ENTER, false, false), EditorAction.NEW_LINE)
                        .map(KeyCombination::getName));
        assertTrue(Shortcuts.same(keys("Shift+Enter"),
                Shortcuts.recorded(pressed(KeyCode.ENTER, true, false), EditorAction.NEW_ELEMENT).orElseThrow()));
        assertTrue(Shortcuts.recorded(pressed(KeyCode.ENTER, false, false), EditorAction.BOLD).isEmpty());
        assertTrue(Shortcuts.recorded(pressed(KeyCode.A, false, false), EditorAction.NEW_LINE).isEmpty(),
                "only Enter is typing for them");
        assertTrue(Shortcuts.same(keys("Ctrl+Enter"),
                Shortcuts.recorded(pressed(KeyCode.ENTER, false, true), EditorAction.BOLD).orElseThrow()));
    }

    @Test
    void everyActionHasANameInEveryLanguage() {
        for (Locale locale : List.of(Locale.ROOT, Locale.GERMAN)) {
            ResourceBundle bundle = ResourceBundle.getBundle(Messages.class.getPackageName() + ".messages", locale);
            for (EditorAction action : EditorAction.values()) {
                assertTrue(bundle.containsKey(action.messageKey()), action + " " + locale);
                assertTrue(bundle.containsKey(action.group().messageKey()), action.group() + " " + locale);
            }
        }
    }
}
