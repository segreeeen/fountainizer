package at.hsol.fountainizer.ui.editorui.settings;

import at.hsol.fountainizer.ui.editorui.common.DialogParts;
import at.hsol.fountainizer.ui.editorui.common.MessageKey;
import at.hsol.fountainizer.ui.editorui.common.Messages;
import at.hsol.fountainizer.ui.editorui.common.Question;
import at.hsol.fountainizer.ui.editorui.settings.EditorAction;
import at.hsol.fountainizer.ui.editorui.settings.Shortcuts;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

import static at.hsol.fountainizer.ui.editorui.common.DialogParts.GAP;

/**
 * The tab "Shortcuts" of the settings (spec, 4.13): every action with its shortcut, grouped like the menu and the
 * toolbar.
 * <ul>
 *   <li>A click into the field of an action records: the next combination pressed becomes its shortcut. Delete or
 *   Backspace removes it, Esc stops without a change. While recording, the keys go to the field only (Enter does
 *   not close the dialog); a combination that is not allowed is explained, and recording goes on.</li>
 *   <li>If another action has the combination, the user is asked whether to move it; that action has none then.
 *   </li>
 *   <li>"Default" for one action, "All to default" for all.</li>
 * </ul>
 * Nothing is used before the dialog is confirmed: the result is {@link #shortcuts()}.
 */
final class ShortcutEditor {

    private static final double FIELD_WIDTH = 180;
    private static final double LIST_HEIGHT = 420;
    private static final String RECORDING = "recording";

    private final BorderPane node = new BorderPane();
    private final Map<EditorAction, Button> fields = new EnumMap<>(EditorAction.class);
    private final Map<EditorAction, Button> defaults = new EnumMap<>(EditorAction.class);
    private final Label message = new Label();
    private Shortcuts shortcuts;
    /** The action whose shortcut is being recorded; null if none is. */
    private EditorAction recording;

    ShortcutEditor(Shortcuts current) {
        this.shortcuts = current;
        GridPane list = new GridPane();
        list.setHgap(GAP);
        list.setVgap(GAP);
        list.setPadding(new Insets(GAP));
        int row = 0;
        EditorAction.Group group = null;
        for (EditorAction action : EditorAction.values()) { // a loop: rows, and a title where a group begins
            if (action.group() != group) {
                group = action.group();
                Label section = DialogParts.section(group.messageKey());
                if (row > 0) {
                    DialogParts.spacedAbove(section);
                }
                list.add(section, 0, row++, 3, 1);
            }
            list.add(new Label(name(action)), 0, row);
            list.add(field(action), 1, row);
            list.add(defaultButton(action), 2, row++);
        }
        ScrollPane scroll = new ScrollPane(list);
        scroll.setFitToWidth(true);
        scroll.setPrefViewportHeight(LIST_HEIGHT); // the whole list would make the dialog higher than a screen

        Button allDefaults = new Button(Messages.get(MessageKey.SHORTCUTS_ALL_DEFAULTS));
        allDefaults.setOnAction(event -> {
            stopRecording();
            shortcuts = Shortcuts.defaults();
            showAll();
        });
        Label hint = DialogParts.note(MessageKey.SHORTCUTS_HINT);
        DialogParts.note(message);
        HBox buttons = new HBox(GAP, allDefaults);
        VBox bottom = new VBox(GAP, message, buttons);
        bottom.setPadding(new Insets(GAP));
        VBox top = new VBox(hint);
        top.setPadding(new Insets(GAP));
        node.setTop(top);
        node.setCenter(scroll);
        node.setBottom(bottom);
        VBox.setVgrow(scroll, Priority.ALWAYS);
        showAll();
    }

    Node node() {
        return node;
    }

    /** The shortcuts as set here. */
    Shortcuts shortcuts() {
        return shortcuts;
    }

    /** The name of the action, as in the menu but without "…". */
    private static String name(EditorAction action) {
        return Messages.withoutEllipsis(action.messageKey());
    }

    private Button field(EditorAction action) {
        Button field = new Button();
        field.getStyleClass().add("shortcut-field");
        field.setMinWidth(FIELD_WIDTH);
        field.setOnAction(event -> startRecording(action));
        field.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (recording == action) {
                event.consume(); // also Enter and Esc, which would close the dialog
                keyPressed(action, event);
            }
        });
        field.addEventFilter(KeyEvent.KEY_RELEASED, event -> {
            if (recording == action) {
                event.consume();
            }
        });
        field.addEventFilter(KeyEvent.KEY_TYPED, event -> {
            if (recording == action) {
                event.consume();
            }
        });
        field.focusedProperty().addListener((observable, wasFocused, focused) -> {
            if (!focused && recording == action) {
                stopRecording();
            }
        });
        fields.put(action, field);
        return field;
    }

    private Button defaultButton(EditorAction action) {
        Button button = new Button(Messages.get(MessageKey.SHORTCUTS_DEFAULT));
        button.setOnAction(event -> {
            stopRecording();
            KeyCombination standard = action.defaultShortcut();
            if (standard == null) {
                change(action, null);
            } else {
                take(action, standard);
            }
        });
        defaults.put(action, button);
        return button;
    }

    private void startRecording(EditorAction action) {
        stopRecording();
        recording = action;
        Button field = fields.get(action);
        field.setText(Messages.get(MessageKey.SHORTCUTS_PRESS));
        field.getStyleClass().add(RECORDING);
        field.requestFocus();
        message.setText("");
    }

    private void stopRecording() {
        if (recording != null) {
            fields.get(recording).getStyleClass().remove(RECORDING);
            recording = null;
            showAll();
        }
    }

    private void keyPressed(EditorAction action, KeyEvent event) {
        if (!event.isShortcutDown() && !event.isAltDown() && !event.isControlDown() && !event.isMetaDown()) {
            if (event.getCode() == KeyCode.ESCAPE) {
                stopRecording();
                return;
            }
            if (event.getCode() == KeyCode.DELETE || event.getCode() == KeyCode.BACK_SPACE) {
                stopRecording();
                change(action, null);
                return;
            }
        }
        Optional<KeyCombination> pressed = Shortcuts.recorded(event, action);
        if (pressed.isEmpty()) {
            if (!event.getCode().isModifierKey()) {
                message.setText(Messages.get(MessageKey.SHORTCUTS_NEEDS_MODIFIER));
            }
            return; // a modifier alone: the user is still pressing the combination
        }
        if (Shortcuts.isReserved(pressed.get())) {
            message.setText(Messages.get(MessageKey.SHORTCUTS_RESERVED, pressed.get().getDisplayText()));
            return; // still recording: another combination can be pressed
        }
        stopRecording();
        take(action, pressed.get());
    }

    /** Gives {@code shortcut} to {@code action}, if it may have it; asks if another action has it. */
    private void take(EditorAction action, KeyCombination shortcut) {
        if (Shortcuts.isReserved(shortcut)) {
            message.setText(Messages.get(MessageKey.SHORTCUTS_RESERVED, shortcut.getDisplayText()));
            return;
        }
        Optional<EditorAction> other = shortcuts.actionWith(shortcut, action);
        if (other.map(taken -> moveAsked(shortcut, taken, action)).orElse(true)) {
            other.ifPresent(taken -> shortcuts = shortcuts.with(taken, null));
            change(action, shortcut);
        }
    }

    private boolean moveAsked(KeyCombination shortcut, EditorAction other, EditorAction action) {
        return Question.of(node.getScene().getWindow(),
                        Messages.get(MessageKey.SHORTCUTS_TAKEN, shortcut.getDisplayText()),
                        Messages.get(MessageKey.SHORTCUTS_TAKEN_TEXT, name(other), name(action)))
                .titled(Messages.get(MessageKey.SETTINGS_TITLE))
                .yes(Messages.get(MessageKey.SHORTCUTS_TAKEN_MOVE))
                .ask();
    }

    private void change(EditorAction action, KeyCombination shortcut) {
        shortcuts = shortcuts.with(action, shortcut);
        message.setText("");
        showAll();
    }

    private void showAll() {
        fields.forEach((action, field) -> {
            if (action != recording) {
                String text = shortcuts.displayText(action);
                field.setText(text.isEmpty() ? Messages.get(MessageKey.SHORTCUTS_NONE) : text);
            }
        });
        defaults.forEach((action, button) -> button.setDisable(shortcuts.isDefault(action)));
    }
}
