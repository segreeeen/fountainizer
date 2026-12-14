package at.felixb.fountainizer.ui.editorui.editor;

import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.ui.editorui.settings.EditorAction;
import at.felixb.fountainizer.ui.editorui.settings.Shortcuts;
import at.felixb.fountainizer.ui.editorui.text.CharacterSuggestions;
import at.felixb.fountainizer.ui.editorui.text.TypedName;
import javafx.application.Platform;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.scene.control.ListView;
import javafx.scene.control.skin.VirtualFlow;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.stage.Popup;
import javafx.stage.PopupWindow;
import javafx.stage.Window;
import org.fxmisc.richtext.CodeArea;

import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Completes character names in a {@link CodeArea}: a list of suggestions below the cursor
 * ({@link CharacterSuggestions}).
 * <ul>
 *   <li>The list opens by itself when a name is being typed ({@link TypedName}); typing on filters it.</li>
 *   <li>Ctrl+Space ({@link EditorAction#COMPLETE_NAME}, can be changed) at the start of an empty line opens it
 *   without typing anything.</li>
 *   <li>Ctrl+Space in the middle of a name completes it with the first suggestion right away.</li>
 *   <li>Up/Down choose, Enter (or a click) takes the chosen name and goes on in the line below it, where the
 *   dialogue goes; Esc closes the list.</li>
 *   <li>A name taken with Ctrl+Space stays in its line, for an extension such as (V.O.) behind it. It is not
 *   completed again, though it may begin a longer one (WILL of WILL'S DATE): the next Enter starts the dialogue.
 *   Typing on suggests again.</li>
 *   <li>When Enter begins a new paragraph, the editor may open the list in its line
 *   ({@link #openForNextCharacter}).</li>
 * </ul>
 */
public final class NameCompletion {

    private static final int VISIBLE_ROWS = 8;
    private static final double ROW_HEIGHT = 24;
    private static final String STYLE_CLASS = "name-completion";

    private final CodeArea area;
    private final Supplier<ParserResult> script;
    private final ListView<String> list = new ListView<>();
    private final Popup popup = new Popup();
    /** Whether the last change of the text was taking a name; it opens no suggestions. */
    private boolean nameTaken;

    /**
     * @param script the parsed current text; asked after a change has been parsed
     */
    NameCompletion(CodeArea area, Supplier<ParserResult> script) {
        this.area = area;
        this.script = script;

        list.getStyleClass().add(STYLE_CLASS);
        list.setFocusTraversable(false); // the keys stay with the editor
        list.setFixedCellSize(ROW_HEIGHT);
        list.setOnMouseClicked(event -> {
            if (event.getButton() == MouseButton.PRIMARY) {
                takeSelected(true);
            }
        });
        popup.getContent().add(list);
        popup.setAutoHide(true);
        popup.setHideOnEscape(false); // Esc is handled below, like the other keys
        popup.setAnchorLocation(PopupWindow.AnchorLocation.CONTENT_TOP_LEFT); // positions mean the list, not its shadow

        area.addEventFilter(KeyEvent.KEY_PRESSED, this::keyPressed);
        // the text listener of the editor runs before the caret has moved; look a moment later
        area.textProperty().addListener((observable, oldText, newText) -> Platform.runLater(this::nameTyped));
        area.caretPositionProperty().addListener((observable, oldPosition, newPosition) -> {
            if (popup.isShowing()) {
                Platform.runLater(this::nameTyped);
            }
        });
        // the list stays at the cursor when the text scrolls, also when it scrolls to a new line just after it opened
        area.caretBoundsProperty().addListener((observable, oldBounds, bounds) -> {
            if (popup.isShowing()) {
                bounds.ifPresentOrElse(caret -> {
                    Point2D position = position(caret, list.getPrefHeight());
                    popup.setX(position.getX());
                    popup.setY(position.getY());
                }, popup::hide);
            }
        });
        area.focusedProperty().addListener((observable, wasFocused, focused) -> {
            if (!focused) {
                popup.hide();
            }
        });
    }

    private void keyPressed(KeyEvent event) {
        if (Shortcuts.current().matches(EditorAction.COMPLETE_NAME, event)) {
            completeOrOpen();
            event.consume();
            return;
        }
        if (!popup.isShowing()) {
            return;
        }
        switch (event.getCode()) {
            case UP -> moveSelection(-1);
            case DOWN -> moveSelection(1);
            case ENTER -> takeSelected(true);
            case ESCAPE -> popup.hide();
            default -> {
                return; // typing goes on in the editor
            }
        }
        event.consume();
    }

    /** Moves the selection up or down, but never past the first or last entry: one is always selected. */
    private void moveSelection(int step) {
        int index = list.getSelectionModel().getSelectedIndex() + step;
        index = Math.max(0, Math.min(index, list.getItems().size() - 1));
        list.getSelectionModel().select(index);
        scrollIntoView(index);
    }

    /**
     * Scrolls as little as needed to show the entry; a visible entry stays where it is. (ListView.scrollTo would
     * always put it at the top, and the names would jump while the selection moves.)
     */
    private void scrollIntoView(int index) {
        if (list.lookup(".virtual-flow") instanceof VirtualFlow<?> flow) {
            flow.scrollTo(index);
        }
    }

    /** After a change: shows the suggestions for the name at the cursor, or hides the list if there is none. */
    private void nameTyped() {
        if (nameTaken) {
            nameTaken = false;
            popup.hide();
            return;
        }
        Optional<TypedName> typed = typedName();
        if (typed.isEmpty() || (typed.get().prefix().isEmpty() && !popup.isShowing())) {
            popup.hide();
            return;
        }
        show(suggestions(typed.get()));
    }

    /** What its shortcut does: completes the name typed, or shows the names to choose from. */
    void completeOrOpen() {
        Optional<TypedName> typed = typedName();
        if (typed.isEmpty()) {
            return;
        }
        List<String> suggestions = suggestions(typed.get());
        if (popup.isShowing() && list.getSelectionModel().getSelectedItem() != null) {
            takeSelected(false);
        } else if (typed.get().prefix().isEmpty()) {
            show(suggestions);
        } else if (!suggestions.isEmpty()) {
            take(typed.get(), suggestions.get(0), false);
        }
    }

    /**
     * Opens the list of the names for the line the cursor is in, a new one after a line of dialogue, if a name can
     * go there and nothing is typed of it yet.
     */
    void openForNextCharacter() {
        typedName().filter(typed -> typed.prefix().isEmpty())
                .ifPresent(typed -> show(suggestions(typed)));
    }

    private void show(List<String> suggestions) {
        if (suggestions.isEmpty()) {
            popup.hide();
            return;
        }
        list.getItems().setAll(suggestions);
        list.getSelectionModel().selectFirst();
        list.scrollTo(0);
        list.setPrefHeight(Math.min(suggestions.size(), VISIBLE_ROWS) * ROW_HEIGHT + 2);
        Optional<Bounds> caret = area.getCaretBounds(); // on the screen
        if (caret.isEmpty()) {
            popup.hide();
            return;
        }
        Point2D position = position(caret.get(), list.getPrefHeight());
        if (popup.isShowing()) {
            popup.setX(position.getX());
            popup.setY(position.getY());
        } else {
            popup.show(area, position.getX(), position.getY());
        }
    }

    /**
     * Where the list goes on the screen: below the cursor, or above it if it does not fit into the window below.
     * It is moved to the left if it would stick out on the right.
     */
    private Point2D position(Bounds caret, double height) {
        Window window = area.getScene().getWindow();
        double windowBottom = window.getY() + window.getHeight();
        double windowRight = window.getX() + window.getWidth();
        boolean fitsBelow = caret.getMaxY() + height <= windowBottom;
        double y = fitsBelow ? caret.getMaxY() : caret.getMinY() - height;
        double x = Math.max(window.getX(), Math.min(caret.getMinX(), windowRight - list.prefWidth(-1)));
        return new Point2D(x, y);
    }

    /** Takes the chosen name; with {@code nextLine}, the cursor goes on in the line below it. */
    private void takeSelected(boolean nextLine) {
        String name = list.getSelectionModel().getSelectedItem();
        if (name != null) {
            typedName().ifPresent(typed -> take(typed, name, nextLine));
        }
        popup.hide();
    }

    /**
     * Replaces what is typed of the name by the whole name; the cursor goes to its end, or with {@code nextLine} to
     * a new line below it, after what else is in the line (an extension such as (V.O.)). A name that needs
     * {@code @} (McCLANE) gets it at the start of the line. All of it is one change, which one undo takes back.
     */
    private void take(TypedName typed, String name, boolean nextLine) {
        if (!area.isEditable()) {
            popup.hide();
            return; // the script can only be read
        }
        int lineStart = area.getAbsolutePosition(area.getCurrentParagraph(), 0);
        int to = area.getCaretPosition();
        String before = area.getText(lineStart, to);
        String completed = typed.complete(before, name);
        if (nextLine) {
            int lineEnd = lineStart + area.getParagraph(area.getCurrentParagraph()).length();
            String rest = area.getText(to, lineEnd);
            nameTaken = true;
            area.replaceText(lineStart, lineEnd, completed + rest + "\n");
            area.moveTo(lineStart + completed.length() + rest.length() + 1);
            area.requestFollowCaret();
        } else {
            nameTaken = !before.equals(completed); // an unchanged text calls no listener
            area.replaceText(lineStart, to, completed);
        }
        popup.hide();
    }

    private Optional<TypedName> typedName() {
        int line = area.getCurrentParagraph();
        String text = area.getParagraph(line).getText();
        int column = area.getCaretColumn();
        boolean afterEmptyLine = line == 0 || area.getParagraph(line - 1).getText().isBlank();
        return TypedName.at(text.substring(0, column), text.substring(column), afterEmptyLine);
    }

    private List<String> suggestions(TypedName typed) {
        return CharacterSuggestions.suggest(script.get(), area.getCurrentParagraph(), typed);
    }
}
