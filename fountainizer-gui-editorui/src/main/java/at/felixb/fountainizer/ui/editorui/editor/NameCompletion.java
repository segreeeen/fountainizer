package at.felixb.fountainizer.ui.editorui.editor;

import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.ui.editorui.settings.EditorAction;
import at.felixb.fountainizer.ui.editorui.settings.Shortcuts;
import at.felixb.fountainizer.ui.editorui.text.CharacterSuggestions;
import at.felixb.fountainizer.ui.editorui.text.TitleKeys;
import at.felixb.fountainizer.ui.editorui.text.TypedName;
import javafx.application.Platform;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.skin.VirtualFlow;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.stage.Popup;
import javafx.stage.PopupWindow;
import javafx.stage.Window;
import org.fxmisc.richtext.CodeArea;

import java.util.AbstractList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * Completes character names in a {@link CodeArea}, and on the title page its keys: a list of suggestions below the
 * cursor ({@link CharacterSuggestions}, {@link TitleKeys}).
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
 *   <li>On the title page the list holds the keys it does not have yet ({@code Author} …) instead of names: when
 *   Enter starts a new line there ({@link #openForTitleKey}), while a key is typed at the start of a line, and with
 *   Ctrl+Space, which also opens it in the first line of the text. Enter (or a click) writes the key with a colon and
 *   a space, and the cursor stays behind it for the value. Opened by Enter, the list has no key chosen yet, so that
 *   another Enter ends the title page as before; Down or typing chooses one.</li>
 *   <li>The names come from the parse of the text. Right after a change it is not there yet: the list then opens
 *   empty and gets its names as soon as the text is parsed ({@link #scriptParsed}). A list that already shows names
 *   is filtered by what is typed meanwhile. Enter in the empty list goes to the editor.</li>
 * </ul>
 */
public final class NameCompletion {

    private static final int VISIBLE_ROWS = 8;
    private static final double ROW_HEIGHT = 24;
    private static final String STYLE_CLASS = "name-completion";

    private final CodeArea area;
    /** Where the cursor is on screen; none while its line is not on screen. */
    private final Supplier<Optional<Bounds>> caret;
    private final Supplier<ParserResult> script;
    /** Whether {@link #script} is the parse of the text as it is now. */
    private final BooleanSupplier parsedNow;
    /** What to do again once the text is parsed, while the list waits for names; null while it waits for none. */
    private Runnable whenParsed;
    /**
     * Whether the list is to be shown as soon as the cursor has a place on the screen: a new line at the end of the
     * text has none before the editor has laid it out.
     */
    private boolean waitsForCaret;
    private final ListView<String> list = new ListView<>();
    private final Popup popup = new Popup();
    /** Whether the last change of the text was taking a name; it opens no suggestions. */
    private boolean nameTaken;
    /** Whether the list shows keys of the title page, not names. */
    private boolean showsKeys;
    /** The keys of the title page of the active parser extensions, suggested after the built-in ones. */
    private Supplier<List<String>> extensionKeys = List::of;

    /**
     * @param script    the latest parse of the text
     * @param parsedNow whether {@code script} is the parse of the text as it is now; if not, the list waits for
     *                  {@link #scriptParsed}
     * @param caret     where the cursor is on screen, also on an empty line, where the text area's own bounds of the
     *                  cursor are not where the line is
     */
    NameCompletion(CodeArea area, Supplier<ParserResult> script, BooleanSupplier parsedNow,
                   Supplier<Optional<Bounds>> caret) {
        this.area = area;
        this.caret = caret;
        this.script = script;
        this.parsedNow = parsedNow;

        list.getStyleClass().add(STYLE_CLASS);
        list.setFocusTraversable(false); // the keys stay with the editor
        list.setFixedCellSize(ROW_HEIGHT);
        list.setOnMouseClicked(event -> {
            if (event.getButton() == MouseButton.PRIMARY) {
                takeSelected(true);
            }
        });
        list.setPlaceholder(new Label()); // the list waiting for names is just empty
        popup.getContent().add(list);
        popup.setAutoHide(true);
        popup.setHideOnEscape(false); // Esc is handled below, like the other keys
        popup.setAnchorLocation(PopupWindow.AnchorLocation.CONTENT_TOP_LEFT); // positions mean the list, not its shadow

        area.addEventFilter(KeyEvent.KEY_PRESSED, this::keyPressed);
        // the text listener of the editor runs before the caret has moved; look a moment later
        area.textProperty().addListener((observable, oldText, newText) -> Platform.runLater(this::nameTyped));
        area.caretPositionProperty().addListener((observable, oldPosition, newPosition) -> {
            if (isOpen()) {
                Platform.runLater(this::nameTyped);
            }
        });
        // the list stays at the cursor when the text scrolls, also when it scrolls to a new line just after it opened
        area.caretBoundsProperty().addListener((observable, oldBounds, bounds) -> followCaret());
        area.focusedProperty().addListener((observable, wasFocused, focused) -> {
            if (!focused) {
                hide();
            }
        });
    }

    /**
     * Puts the list where the cursor is now, after the text moved or scrolled: shows a list that waits for the cursor
     * to have a place, and hides one whose cursor left the screen.
     */
    void followCaret() {
        if (!isOpen()) {
            return;
        }
        Optional<Bounds> bounds = caret.get();
        if (waitsForCaret && bounds.isPresent()) {
            waitsForCaret = false;
            Point2D position = position(bounds.get(), list.getPrefHeight());
            popup.show(area, position.getX(), position.getY());
        } else if (popup.isShowing()) {
            bounds.ifPresentOrElse(place -> {
                Point2D position = position(place, list.getPrefHeight());
                if (position.getX() != popup.getX() || position.getY() != popup.getY()) {
                    popup.setX(position.getX());
                    popup.setY(position.getY());
                }
            }, this::hide);
        }
    }

    /** Whether the list is shown, or is to be shown as soon as the cursor has a place. */
    private boolean isOpen() {
        return popup.isShowing() || waitsForCaret;
    }

    private void hide() {
        waitsForCaret = false;
        whenParsed = null;
        popup.hide();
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
            case ENTER -> {
                if (list.getSelectionModel().getSelectedItem() == null) {
                    hide();
                    return; // nothing chosen: Enter goes to the editor
                }
                takeSelected(true);
            }
            case ESCAPE -> hide();
            default -> {
                return; // typing goes on in the editor
            }
        }
        event.consume();
    }

    /**
     * Moves the selection up or down, but never past the first or last entry; with none chosen, either key chooses
     * the first.
     */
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

    /**
     * Tells that the text as it is now has been parsed: a list that waits for names gets them, or closes if there
     * are none.
     */
    void scriptParsed() {
        Runnable waiting = whenParsed;
        whenParsed = null;
        if (waiting != null && isOpen()) {
            waiting.run();
        }
    }

    /**
     * Whether the names can be suggested now. If not, the list opens empty, or a list of names is filtered by what
     * is typed, and {@code again} runs once the text is parsed.
     */
    private boolean namesReady(TypedName typed, Runnable again) {
        if (parsedNow.getAsBoolean()) {
            return true;
        }
        if (isOpen() && !showsKeys) {
            String prefix = typed.prefix().toLowerCase(Locale.ROOT);
            List<String> kept = list.getItems().stream()
                    .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix)).toList();
            if (!kept.equals(list.getItems())) {
                showList(kept, true);
            }
        } else {
            showsKeys = false;
            showList(List.of(), true);
        }
        whenParsed = again;
        return false;
    }

    /** Suggests from now on also the keys of the title page that {@code keys} gives, after the built-in ones. */
    void useExtensionKeys(Supplier<List<String>> keys) {
        extensionKeys = keys;
    }

    /**
     * After a change: shows the suggestions for the key or the name at the cursor, or hides the list if there is
     * none.
     */
    private void nameTyped() {
        if (nameTaken) {
            nameTaken = false;
            hide();
            return;
        }
        Optional<TitleKeys.Typed> key = typedKey(false);
        if (key.isPresent()) {
            List<String> keys = keySuggestions(key.get());
            // in the first line a character may be typed as well: what fits no key gets the names
            if (area.getCurrentParagraph() > 0 || !keys.isEmpty()) {
                if (key.get().prefix().isEmpty() && !isOpen()) {
                    hide();
                } else {
                    showKeys(keys);
                }
                return;
            }
        }
        Optional<TypedName> typed = typedName();
        if (typed.isEmpty() || (typed.get().prefix().isEmpty() && !isOpen())) {
            hide();
            return;
        }
        if (namesReady(typed.get(), this::nameTyped)) {
            show(suggestions(typed.get()));
        }
    }

    /** What its shortcut does: completes the key or the name typed, or shows the ones to choose from. */
    void completeOrOpen() {
        Optional<TitleKeys.Typed> key = typedKey(true);
        if (key.isPresent()) {
            List<String> keys = keySuggestions(key.get());
            if (popup.isShowing() && list.getSelectionModel().getSelectedItem() != null) {
                takeSelected(false);
            } else if (key.get().prefix().isEmpty()) {
                showKeys(keys);
            } else if (!keys.isEmpty()) {
                takeKey(keys.getFirst());
            }
            return;
        }
        Optional<TypedName> typed = typedName();
        if (typed.isEmpty() || !namesReady(typed.get(), this::completeOrOpen)) {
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
                .filter(typed -> namesReady(typed, this::openForNextCharacter))
                .ifPresent(typed -> show(suggestions(typed)));
    }

    /**
     * Opens the list of the keys the title page does not have yet, if the cursor is in an empty line of it. No key is
     * chosen yet: Enter then goes to the editor.
     */
    void openForTitleKey() {
        typedKey(false).filter(typed -> typed.prefix().isEmpty())
                .ifPresent(typed -> {
                    showKeys(keySuggestions(typed));
                    list.getSelectionModel().clearSelection();
                });
    }

    private void showKeys(List<String> keys) {
        showsKeys = true;
        showList(keys, false);
    }

    private void show(List<String> suggestions) {
        showsKeys = false;
        showList(suggestions, false);
    }

    /**
     * Shows {@code suggestions} below the cursor, the first one chosen; hides the list if there are none, unless
     * it {@code waits} for names: then it shows an empty row.
     */
    private void showList(List<String> suggestions, boolean waits) {
        if (suggestions.isEmpty() && !waits) {
            hide();
            return;
        }
        list.getItems().setAll(suggestions);
        list.getSelectionModel().selectFirst();
        list.scrollTo(0);
        list.setPrefHeight(Math.clamp(suggestions.size(), 1, VISIBLE_ROWS) * ROW_HEIGHT + 2);
        Optional<Bounds> bounds = caret.get(); // on the screen
        if (bounds.isEmpty()) {
            popup.hide();
            waitsForCaret = true; // shown when the cursor gets its place
            return;
        }
        waitsForCaret = false;
        Point2D position = position(bounds.get(), list.getPrefHeight());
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

    /**
     * Takes the chosen key or name; with {@code nextLine}, the cursor goes on in the line below a name. After a key
     * it stays in its line, for the value.
     */
    private void takeSelected(boolean nextLine) {
        String chosen = list.getSelectionModel().getSelectedItem();
        if (chosen != null && showsKeys) {
            takeKey(chosen);
        } else if (chosen != null) {
            typedName().ifPresent(typed -> take(typed, chosen, nextLine));
        }
        hide();
    }

    /** Replaces what is typed of the key by the key, a colon and a space; the cursor goes behind them. */
    private void takeKey(String key) {
        if (!area.isEditable()) {
            hide();
            return; // the script can only be read
        }
        int lineStart = area.getAbsolutePosition(area.getCurrentParagraph(), 0);
        String completed = TitleKeys.complete(key);
        nameTaken = true;
        area.replaceText(lineStart, area.getCaretPosition(), completed);
        area.moveTo(lineStart + completed.length());
        area.requestFollowCaret();
        hide();
    }

    /**
     * Replaces what is typed of the name by the whole name; the cursor goes to its end, or with {@code nextLine} to
     * a new line below it, after what else is in the line (an extension such as (V.O.)). A name that needs
     * {@code @} (McCLANE) gets it at the start of the line. All of it is one change, which one undo takes back.
     */
    private void take(TypedName typed, String name, boolean nextLine) {
        if (!area.isEditable()) {
            hide();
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
        hide();
    }

    private Optional<TypedName> typedName() {
        int line = area.getCurrentParagraph();
        String text = area.getParagraph(line).getText();
        int column = area.getCaretColumn();
        boolean afterEmptyLine = line == 0 || area.getParagraph(line - 1).getText().isBlank();
        return TypedName.at(text.substring(0, column), text.substring(column), afterEmptyLine);
    }

    /** What is typed of a key of the title page at the cursor; {@code asked} with the shortcut. */
    private Optional<TitleKeys.Typed> typedKey(boolean asked) {
        int line = area.getCurrentParagraph();
        String text = area.getParagraph(line).getText();
        int column = area.getCaretColumn();
        return TitleKeys.at(lines(), line, text.substring(0, column), text.substring(column), asked);
    }

    private List<String> keySuggestions(TitleKeys.Typed typed) {
        return TitleKeys.suggest(lines(), area.getCurrentParagraph(), typed, extensionKeys.get());
    }

    /**
     * The lines of the text as a view, not a copy: the title page is only read as far as it goes, and copying a long
     * text on every key would cost more than that.
     */
    private List<String> lines() {
        return new AbstractList<>() {
            @Override
            public String get(int index) {
                return area.getParagraph(index).getText();
            }

            @Override
            public int size() {
                return area.getParagraphs().size();
            }
        };
    }

    private List<String> suggestions(TypedName typed) {
        return CharacterSuggestions.suggest(script.get(), area.getCurrentParagraph(), typed);
    }
}
