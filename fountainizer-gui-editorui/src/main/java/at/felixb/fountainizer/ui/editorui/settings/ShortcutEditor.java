package at.felixb.fountainizer.ui.editorui.settings;

import at.felixb.fountainizer.ui.editorui.common.DialogParts;
import at.felixb.fountainizer.ui.editorui.common.MessageKey;
import at.felixb.fountainizer.ui.editorui.common.Messages;
import at.felixb.fountainizer.ui.editorui.common.Question;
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

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import static at.felixb.fountainizer.ui.editorui.common.DialogParts.GAP;

/**
 * The tab "Shortcuts" of the settings: every command with its shortcut, in sections like the menu and the
 * toolbar.
 * <ul>
 *   <li>A click into the field of a command records: the next combination pressed becomes its shortcut. Delete or
 *   Backspace removes it, Esc stops without a change. While recording, the keys go to the field only (Enter does
 *   not close the dialog); a combination that is not allowed is explained, and recording goes on.</li>
 *   <li>If another command has the combination, the user is asked whether to move it; that command has none then.
 *   </li>
 *   <li>"Default" for one command, "All to default" for all.</li>
 * </ul>
 * Nothing is used before the dialog is confirmed: the result is {@link #shortcuts()}.
 */
final class ShortcutEditor {

    private static final double FIELD_WIDTH = 180;
    private static final double LIST_HEIGHT = 420;
    private static final String RECORDING = "recording";

    private final BorderPane node = new BorderPane();
    private final Map<Command, Button> fields = new LinkedHashMap<>();
    private final Map<Command, Button> defaults = new LinkedHashMap<>();
    private final Label message = new Label();
    private Shortcuts shortcuts;
    /** The command whose shortcut is being recorded; null if none is. */
    private Command recording;

    ShortcutEditor(Shortcuts current) {
        this.shortcuts = current;
        GridPane list = new GridPane();
        list.setHgap(GAP);
        list.setVgap(GAP);
        list.setPadding(new Insets(GAP));
        int row = 0;
        Command.Section section = null;
        for (Command command : current.commands()) { // a loop: rows, and a title where a section begins
            if (!command.section().equals(section)) {
                section = command.section();
                Label title = DialogParts.section(section.title());
                if (row > 0) {
                    DialogParts.spacedAbove(title);
                }
                list.add(title, 0, row++, 3, 1);
            }
            list.add(new Label(command.label()), 0, row);
            list.add(field(command), 1, row);
            list.add(defaultButton(command), 2, row++);
        }
        ScrollPane scroll = new ScrollPane(list);
        scroll.setFitToWidth(true);
        scroll.setPrefViewportHeight(LIST_HEIGHT); // the whole list would make the dialog higher than a screen

        Button allDefaults = new Button(Messages.get(MessageKey.SHORTCUTS_ALL_DEFAULTS));
        allDefaults.setOnAction(event -> {
            stopRecording();
            shortcuts = Shortcuts.defaults(shortcuts.commands());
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

    private Button field(Command command) {
        Button field = new Button();
        field.getStyleClass().add("shortcut-field");
        field.setMinWidth(FIELD_WIDTH);
        field.setOnAction(event -> startRecording(command));
        field.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (recording == command) {
                event.consume(); // also Enter and Esc, which would close the dialog
                keyPressed(command, event);
            }
        });
        field.addEventFilter(KeyEvent.KEY_RELEASED, event -> {
            if (recording == command) {
                event.consume();
            }
        });
        field.addEventFilter(KeyEvent.KEY_TYPED, event -> {
            if (recording == command) {
                event.consume();
            }
        });
        field.focusedProperty().addListener((observable, wasFocused, focused) -> {
            if (!focused && recording == command) {
                stopRecording();
            }
        });
        fields.put(command, field);
        return field;
    }

    private Button defaultButton(Command command) {
        Button button = new Button(Messages.get(MessageKey.SHORTCUTS_DEFAULT));
        button.setOnAction(event -> {
            stopRecording();
            command.defaultShortcut().ifPresentOrElse(standard -> take(command, standard),
                    () -> change(command, null));
        });
        defaults.put(command, button);
        return button;
    }

    private void startRecording(Command command) {
        stopRecording();
        recording = command;
        Button field = fields.get(command);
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

    private void keyPressed(Command command, KeyEvent event) {
        if (!event.isShortcutDown() && !event.isAltDown() && !event.isControlDown() && !event.isMetaDown()) {
            if (event.getCode() == KeyCode.ESCAPE) {
                stopRecording();
                return;
            }
            if (event.getCode() == KeyCode.DELETE || event.getCode() == KeyCode.BACK_SPACE) {
                stopRecording();
                change(command, null);
                return;
            }
        }
        Optional<KeyCombination> pressed = Shortcuts.recorded(event, command);
        if (pressed.isEmpty()) {
            if (!event.getCode().isModifierKey()) {
                message.setText(Messages.get(Shortcuts.onMac()
                        ? MessageKey.SHORTCUTS_NEEDS_MODIFIER_MAC : MessageKey.SHORTCUTS_NEEDS_MODIFIER));
            }
            return; // a modifier alone: the user is still pressing the combination
        }
        if (Shortcuts.isReserved(pressed.get())) {
            message.setText(Messages.get(MessageKey.SHORTCUTS_RESERVED, pressed.get().getDisplayText()));
            return; // still recording: another combination can be pressed
        }
        stopRecording();
        take(command, pressed.get());
    }

    /** Gives {@code shortcut} to {@code command}, if it may have it; asks if another command has it. */
    private void take(Command command, KeyCombination shortcut) {
        if (Shortcuts.isReserved(shortcut)) {
            message.setText(Messages.get(MessageKey.SHORTCUTS_RESERVED, shortcut.getDisplayText()));
            return;
        }
        Optional<Command> other = shortcuts.commandWith(shortcut, command);
        if (other.map(taken -> moveAsked(shortcut, taken, command)).orElse(true)) {
            other.ifPresent(taken -> shortcuts = shortcuts.with(taken, null));
            change(command, shortcut);
        }
    }

    private boolean moveAsked(KeyCombination shortcut, Command other, Command command) {
        return Question.of(node.getScene().getWindow(),
                        Messages.get(MessageKey.SHORTCUTS_TAKEN, shortcut.getDisplayText()),
                        Messages.get(MessageKey.SHORTCUTS_TAKEN_TEXT, other.label(), command.label()))
                .titled(Messages.get(MessageKey.SETTINGS_TITLE))
                .yes(Messages.get(MessageKey.SHORTCUTS_TAKEN_MOVE))
                .ask();
    }

    private void change(Command command, KeyCombination shortcut) {
        shortcuts = shortcuts.with(command, shortcut);
        message.setText("");
        showAll();
    }

    private void showAll() {
        fields.forEach((command, field) -> {
            if (command != recording) {
                String text = shortcuts.displayText(command);
                field.setText(text.isEmpty() ? Messages.get(MessageKey.SHORTCUTS_NONE) : text);
            }
        });
        defaults.forEach((command, button) -> button.setDisable(shortcuts.isDefault(command)));
    }
}
