package at.felixb.fountainizer.ui.editorui.settings;

import at.felixb.fountainizer.ui.editorui.common.Messages;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Properties;

/**
 * The shortcut of every {@link Command}: the defaults, as changed by the user. Kept in
 * {@code ~/.fountainizer/settings.properties} as {@code shortcut.<command id>=<combination>}, {@code none} for a
 * command whose shortcut was removed; a missing or unreadable entry means the default.
 * <p>
 * The shortcuts are kept by the id of the command, not by a constant of an enum: that way plugins can add commands
 * of their own later, and the settings file stays as it was.
 * <p>
 * The shortcuts in use are {@link #current()}; menus and tooltips follow {@link #property()}.
 */
public final class Shortcuts {

    private static final System.Logger LOG = System.getLogger(Shortcuts.class.getName());
    private static final String KEY_PREFIX = "shortcut.";
    private static final String NONE = "none";
    private static final boolean MAC = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("mac");

    /** Whether the editor runs on macOS, where the shortcut key is Cmd and the menus sit at the top of the screen. */
    public static boolean onMac() {
        return MAC;
    }
    /** What the editor does with these itself (undo, redo, cut, copy, paste, select all); they cannot be taken. */
    private static final List<KeyCombination> RESERVED = List.of("Shortcut+Z", "Shortcut+Y", "Shortcut+Shift+Z",
            "Shortcut+X", "Shortcut+C", "Shortcut+V", "Shortcut+A").stream().map(KeyCombination::valueOf).toList();

    private static final ReadOnlyObjectWrapper<Shortcuts> CURRENT = new ReadOnlyObjectWrapper<>(defaults());

    /** Every command that can have a shortcut, in the order of the list in the settings. */
    private final List<Command> commands;
    /** The shortcut of every command, by its id; null for a command without one. */
    private final Map<String, KeyCombination> shortcuts;

    private Shortcuts(List<Command> commands, Map<String, KeyCombination> shortcuts) {
        this.commands = commands;
        this.shortcuts = shortcuts;
    }

    /** Equal if they have the same commands, each with the same shortcut. */
    @Override
    public boolean equals(Object other) {
        return other instanceof Shortcuts that && commands.equals(that.commands) && shortcuts.equals(that.shortcuts);
    }

    @Override
    public int hashCode() {
        return Objects.hash(commands, shortcuts);
    }

    /** The editor's own commands, each with its default shortcut. */
    static Shortcuts defaults() {
        return defaults(List.<Command>of(EditorAction.values()));
    }

    static Shortcuts defaults(List<Command> commands) {
        Map<String, KeyCombination> shortcuts = new HashMap<>();
        commands.forEach(command -> shortcuts.put(command.id(), command.defaultShortcut().orElse(null)));
        return new Shortcuts(List.copyOf(commands), shortcuts);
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

    /** Every command that can have a shortcut, in the order of the list in the settings. */
    public List<Command> commands() {
        return commands;
    }

    /** The shortcut of {@code command}; none if it has none. */
    public Optional<KeyCombination> of(Command command) {
        return Optional.ofNullable(shortcuts.get(command.id()));
    }

    /** Whether {@code event} is the shortcut of {@code command}. */
    public boolean matches(Command command, KeyEvent event) {
        return of(command).filter(shortcut -> shortcut.match(event)).isPresent();
    }

    /** "Ctrl+B" as shown on this platform; empty if the command has no shortcut. */
    String displayText(Command command) {
        return of(command).map(KeyCombination::getDisplayText).orElse("");
    }

    /** The tooltip of the button of {@code action}, with its shortcut: "Fett (Strg+B)". */
    public String tooltip(EditorAction action) {
        return tooltip(Messages.get(action.tipKey()), action);
    }

    /** The tooltip {@code tip} of a button of {@code command}, with its shortcut: "Fett (Strg+B)". */
    public String tooltip(String tip, Command command) {
        String shortcut = displayText(command);
        return shortcut.isEmpty() ? tip : tip + " (" + shortcut + ")";
    }

    boolean isDefault(Command command) {
        Optional<KeyCombination> standard = command.defaultShortcut();
        return of(command).map(shortcut -> standard.filter(keys -> same(shortcut, keys)).isPresent())
                .orElse(standard.isEmpty());
    }

    /** The other command that has {@code shortcut} already, if one has. */
    Optional<Command> commandWith(KeyCombination shortcut, Command except) {
        return commands.stream()
                .filter(command -> !command.id().equals(except.id()))
                .filter(command -> of(command).filter(own -> same(own, shortcut)).isPresent())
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

    // ---- Commands of plugins ----

    /**
     * What adding a command gave.
     *
     * @param shortcuts     with the command
     * @param defaultTakenBy the command that has the default shortcut of the new one already, if one has: then the
     *                       new one gets none
     */
    public record Added(Shortcuts shortcuts, Optional<Command> defaultTakenBy) {
    }

    /**
     * With {@code command} at the end of the list, such as the action of a plugin. Its shortcut is the one saved in
     * {@code settings}, as {@link #load} reads it; without one, its default, unless another command has that already
     * or the editor uses it itself.
     */
    public Added withCommand(Command command, Properties settings) {
        List<Command> more = new ArrayList<>(commands);
        more.removeIf(existing -> existing.id().equals(command.id()));
        more.add(command);
        Shortcuts added = new Shortcuts(List.copyOf(more), new HashMap<>(shortcuts)).withDefault(command);
        String saved = settings.getProperty(KEY_PREFIX + command.id());
        if (saved != null && saved.strip().equals(NONE)) {
            return new Added(added.with(command, null), Optional.empty());
        }
        Optional<KeyCombination> read = saved == null || saved.isBlank() ? Optional.empty() : parse(saved);
        if (read.isPresent()) {
            return new Added(added.with(command, read.get()), Optional.empty());
        }
        Optional<KeyCombination> standard = command.defaultShortcut();
        Optional<Command> taken = standard.flatMap(keys -> commandWith(keys, command));
        if (taken.isPresent() || standard.filter(Shortcuts::isReserved).isPresent()) {
            return new Added(added.with(command, null), taken);
        }
        return new Added(added, Optional.empty());
    }

    /** Without the command with this id, such as the action of a plugin that is gone. */
    public Shortcuts withoutCommand(String id) {
        Map<String, KeyCombination> fewer = new HashMap<>(shortcuts);
        fewer.remove(id);
        return new Shortcuts(commands.stream().filter(command -> !command.id().equals(id)).toList(), fewer);
    }

    /** A shortcut as the settings file has it; empty if it cannot be read. */
    private static Optional<KeyCombination> parse(String value) {
        try {
            return Optional.of(KeyCombination.valueOf(value.strip()));
        } catch (IllegalArgumentException e) {
            LOG.log(System.Logger.Level.WARNING, "Not a shortcut, the default stays: " + value, e);
            return Optional.empty();
        }
    }

    // ---- Changes ----

    /** With {@code shortcut} for {@code command}; null removes its shortcut. */
    Shortcuts with(Command command, KeyCombination shortcut) {
        Map<String, KeyCombination> changed = new HashMap<>(shortcuts);
        changed.put(command.id(), shortcut);
        return new Shortcuts(commands, changed);
    }

    Shortcuts withDefault(Command command) {
        return with(command, command.defaultShortcut().orElse(null));
    }

    /**
     * The shortcut that a key press makes, while one is recorded in the settings for {@code command}. Nothing for a
     * modifier alone (the user is still pressing the combination), nor for a key without Ctrl, Alt or Meta, except
     * F1 to F24: pressing it while typing would run the action. Enter is typing for the actions of line breaks
     * ({@link Command#takesPlainEnter()}): they may have it alone, or with Shift; so may the actions that take Tab
     * ({@link Command#takesPlainTab()}).
     */
    static Optional<KeyCombination> recorded(KeyEvent event, Command command) {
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
        if (modifiers.isEmpty() && !code.isFunctionKey() && !(code == KeyCode.ENTER && command.takesPlainEnter())
                && !(code == KeyCode.TAB && command.takesPlainTab())) {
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
        for (Command command : shortcuts.commands) { // a loop: each shortcut read builds on those before
            String value = properties.getProperty(KEY_PREFIX + command.id());
            if (value == null || value.isBlank()) {
                continue;
            }
            if (value.strip().equals(NONE)) {
                shortcuts = shortcuts.with(command, null);
                continue;
            }
            try {
                shortcuts = shortcuts.with(command, KeyCombination.valueOf(value.strip()));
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
        commands.forEach(command -> entries.put(KEY_PREFIX + command.id(),
                of(command).map(KeyCombination::getName).orElse(NONE)));
        return entries;
    }
}
