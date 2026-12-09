package at.hsol.fountainizer.ui.editorui.settings;

import at.hsol.fountainizer.ui.editorui.common.Messages;
import at.hsol.fountainizer.ui.editorui.settings.EditorAction;
import at.hsol.fountainizer.ui.editorui.settings.SettingsFile;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.stream.Stream;

/**
 * The shortcut of every {@link EditorAction} (spec, 4.13): the defaults, as changed by the user. Kept in
 * {@code ~/.fountainizer/settings.properties} as {@code shortcut.<action>=<combination>}, {@code none} for an action
 * whose shortcut was removed; a missing or unreadable entry means the default.
 * <p>
 * The shortcuts in use are {@link #current()}; menus and tooltips follow {@link #property()}.
 */
public final class Shortcuts {

    private static final System.Logger LOG = System.getLogger(Shortcuts.class.getName());
    private static final String KEY_PREFIX = "shortcut.";
    private static final String NONE = "none";
    private static final boolean MAC = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("mac");
    /** What the editor does with these itself (undo, redo, cut, copy, paste, select all); they cannot be taken. */
    private static final List<KeyCombination> RESERVED = List.of("Shortcut+Z", "Shortcut+Y", "Shortcut+Shift+Z",
            "Shortcut+X", "Shortcut+C", "Shortcut+V", "Shortcut+A").stream().map(KeyCombination::valueOf).toList();

    private static final ReadOnlyObjectWrapper<Shortcuts> CURRENT = new ReadOnlyObjectWrapper<>(defaults());

    /** Every action, with null for none. */
    private final Map<EditorAction, KeyCombination> shortcuts;

    private Shortcuts(Map<EditorAction, KeyCombination> shortcuts) {
        this.shortcuts = shortcuts;
    }

    static Shortcuts defaults() {
        Map<EditorAction, KeyCombination> shortcuts = new EnumMap<>(EditorAction.class);
        Stream.of(EditorAction.values()).forEach(action -> shortcuts.put(action, action.defaultShortcut()));
        return new Shortcuts(shortcuts);
    }

    // ---- In use ----

    /** Uses {@code shortcuts} in all windows. Call on the JavaFX thread. */
    public static void use(Shortcuts shortcuts) {
        CURRENT.set(shortcuts);
    }

    public static Shortcuts current() {
        return CURRENT.get();
    }

    public static ReadOnlyObjectProperty<Shortcuts> property() {
        return CURRENT.getReadOnlyProperty();
    }

    // ---- Questions ----

    /** The shortcut of {@code action}; none if it has none. */
    public Optional<KeyCombination> of(EditorAction action) {
        return Optional.ofNullable(shortcuts.get(action));
    }

    /** Whether {@code event} is the shortcut of {@code action}. */
    public boolean matches(EditorAction action, KeyEvent event) {
        return of(action).filter(shortcut -> shortcut.match(event)).isPresent();
    }

    /** "Ctrl+B" as shown on this platform; empty if the action has no shortcut. */
    String displayText(EditorAction action) {
        return of(action).map(KeyCombination::getDisplayText).orElse("");
    }

    /** The tooltip of the button of {@code action}, with its shortcut: "Fett (Strg+B)". */
    public String tooltip(EditorAction action) {
        String tip = Messages.get(action.messageKey() + ".tip");
        String shortcut = displayText(action);
        return shortcut.isEmpty() ? tip : tip + " (" + shortcut + ")";
    }

    boolean isDefault(EditorAction action) {
        KeyCombination standard = action.defaultShortcut();
        return of(action).map(shortcut -> standard != null && same(shortcut, standard)).orElse(standard == null);
    }

    /** The other action that has {@code shortcut} already, if one has. */
    Optional<EditorAction> actionWith(KeyCombination shortcut, EditorAction except) {
        return Stream.of(EditorAction.values())
                .filter(action -> action != except && of(action).filter(own -> same(own, shortcut)).isPresent())
                .findFirst();
    }

    /** Whether the editor uses {@code shortcut} itself (copy, paste …), so no action can have it. */
    static boolean isReserved(KeyCombination shortcut) {
        return RESERVED.stream().anyMatch(reserved -> same(reserved, shortcut));
    }

    /**
     * Whether two shortcuts are the same keys on this platform: "Shortcut+B" (the platform's key) is "Ctrl+B" on
     * Linux and Windows, "Meta+B" on a Mac.
     */
    static boolean same(KeyCombination a, KeyCombination b) {
        if (a instanceof KeyCodeCombination codeA && b instanceof KeyCodeCombination codeB) {
            return keys(codeA).equals(keys(codeB));
        }
        return a.equals(b);
    }

    private static List<Object> keys(KeyCodeCombination combination) {
        boolean shortcut = combination.getShortcut() == KeyCombination.ModifierValue.DOWN;
        return List.of(combination.getCode(),
                combination.getShift() == KeyCombination.ModifierValue.DOWN,
                combination.getAlt() == KeyCombination.ModifierValue.DOWN,
                combination.getControl() == KeyCombination.ModifierValue.DOWN || (shortcut && !MAC),
                combination.getMeta() == KeyCombination.ModifierValue.DOWN || (shortcut && MAC));
    }

    // ---- Changes ----

    /** With {@code shortcut} for {@code action}; null removes its shortcut. */
    Shortcuts with(EditorAction action, KeyCombination shortcut) {
        Map<EditorAction, KeyCombination> changed = new EnumMap<>(shortcuts);
        changed.put(action, shortcut);
        return new Shortcuts(changed);
    }

    Shortcuts withDefault(EditorAction action) {
        return with(action, action.defaultShortcut());
    }

    /**
     * The shortcut that a key press makes, while one is recorded in the settings for {@code action}. Nothing for a
     * modifier alone (the user is still pressing the combination), nor for a key without Ctrl, Alt or Meta, except
     * F1 to F24: pressing it while typing would run the action. Enter is typing for the actions of line breaks
     * ({@link EditorAction#takesPlainEnter()}): they may have it alone, or with Shift (spec, 4.45).
     */
    static Optional<KeyCombination> recorded(KeyEvent event, EditorAction action) {
        KeyCode code = event.getCode();
        if (code == null || code == KeyCode.UNDEFINED || code.isModifierKey()) {
            return Optional.empty();
        }
        List<KeyCombination.Modifier> modifiers = new ArrayList<>();
        boolean shortcut = event.isShortcutDown();
        if (shortcut) {
            modifiers.add(KeyCombination.SHORTCUT_DOWN); // the same keys on every platform
        }
        if (event.isControlDown() && (MAC || !shortcut)) {
            modifiers.add(KeyCombination.CONTROL_DOWN);
        }
        if (event.isMetaDown() && (!MAC || !shortcut)) {
            modifiers.add(KeyCombination.META_DOWN);
        }
        if (event.isAltDown()) {
            modifiers.add(KeyCombination.ALT_DOWN);
        }
        if (modifiers.isEmpty() && !code.isFunctionKey() && !(code == KeyCode.ENTER && action.takesPlainEnter())) {
            return Optional.empty();
        }
        if (event.isShiftDown()) {
            modifiers.add(KeyCombination.SHIFT_DOWN);
        }
        return Optional.of(new KeyCodeCombination(code, modifiers.toArray(KeyCombination.Modifier[]::new)));
    }

    // ---- Settings file ----

    /** The shortcuts in {@code file}; the defaults if there is none. */
    public static Shortcuts load(Path file) {
        try {
            return fromProperties(SettingsFile.read(file));
        } catch (IOException e) {
            LOG.log(System.Logger.Level.WARNING, "The shortcuts could not be read from " + file, e);
            return defaults();
        }
    }

    static Shortcuts fromProperties(Properties properties) {
        Shortcuts shortcuts = defaults();
        for (EditorAction action : EditorAction.values()) { // a loop: each shortcut read builds on those before
            String value = properties.getProperty(KEY_PREFIX + action.camelCase());
            if (value == null || value.isBlank()) {
                continue;
            }
            if (value.strip().equals(NONE)) {
                shortcuts = shortcuts.with(action, null);
                continue;
            }
            try {
                shortcuts = shortcuts.with(action, KeyCombination.valueOf(value.strip()));
            } catch (IllegalArgumentException e) {
                LOG.log(System.Logger.Level.WARNING, "Not a shortcut, the default stays: " + value, e);
            }
        }
        return shortcuts;
    }

    /** Writes every shortcut to {@code file}; other entries there stay as they are. */
    public void save(Path file) {
        SettingsFile.update(file, entries());
    }

    Map<String, String> entries() {
        Map<String, String> entries = new LinkedHashMap<>();
        shortcuts.forEach((action, shortcut) ->
                entries.put(KEY_PREFIX + action.camelCase(), shortcut == null ? NONE : shortcut.getName()));
        return entries;
    }
}
