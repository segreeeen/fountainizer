package at.hsol.fountainizer.ui.editorui.search;

import at.hsol.fountainizer.ui.editorui.common.DialogParts;
import at.hsol.fountainizer.ui.editorui.common.MessageKey;
import at.hsol.fountainizer.ui.editorui.common.Messages;
import at.hsol.fountainizer.ui.editorui.common.Symbols;
import at.hsol.fountainizer.ui.editorui.dock.DockBars;
import at.hsol.fountainizer.ui.editorui.script.ScriptDocument;
import at.hsol.fountainizer.ui.editorui.search.Finder;
import at.hsol.fountainizer.ui.editorui.text.TextSearch;
import javafx.css.PseudoClass;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;

import java.util.Set;
import java.util.stream.Stream;

/**
 * The search bar of a window (spec, 4.32): a field, where the search is ("3 von 293"), up and down, and whether
 * case matters. Searches in the script in front as it is typed; Enter goes to the next place, Shift+Enter to the
 * one before, Escape hides the bar.
 */
public final class SearchBar implements DockBars.Bar {

    private static final PseudoClass NOTHING_FOUND = PseudoClass.getPseudoClass("none");
    private static final double FIELD_WIDTH = 260;

    private final TextField field = new TextField();
    private final Label status = new Label();
    private final CheckBox matchCase = new CheckBox(Messages.get(MessageKey.SEARCH_CASE));
    private final HBox node;
    private final Finder finder;
    private boolean open;
    /** While the dialog Suchen/Ersetzen is open, it marks, not the bar (spec, 4.32). */
    private boolean paused;
    private Runnable closed = () -> { };

    public SearchBar() {
        finder = new Finder(this::query, () -> open && !paused, this::showStatus);
        field.setPromptText(Messages.get(MessageKey.SEARCH_PROMPT));
        field.setPrefWidth(FIELD_WIDTH);
        field.getStyleClass().add("search-field");
        status.getStyleClass().add("find-status");
        status.setMinWidth(Region.USE_PREF_SIZE);
        Button up = new Button(Symbols.PREVIOUS);
        up.setTooltip(new Tooltip(Messages.get(MessageKey.SEARCH_PREVIOUS_TIP)));
        up.setOnAction(event -> finder.step(false));
        Button down = new Button(Symbols.NEXT);
        down.setTooltip(new Tooltip(Messages.get(MessageKey.SEARCH_NEXT_TIP)));
        down.setOnAction(event -> finder.step(true));
        matchCase.setTooltip(new Tooltip(Messages.get(MessageKey.FIND_CASE_SENSITIVE)));
        Stream.of(up, down, matchCase).forEach(control -> control.setFocusTraversable(false));
        node = new HBox(DialogParts.SMALL_GAP, field, status, up, down, matchCase);
        node.setAlignment(Pos.CENTER_LEFT);
        node.getStyleClass().add("search-bar");

        field.textProperty().addListener((observable, old, text) -> finder.search(true));
        matchCase.selectedProperty().addListener((observable, old, on) -> finder.search(true));
        node.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (event.getCode() == KeyCode.ESCAPE) {
                close();
                event.consume();
            } else if (event.getCode() == KeyCode.ENTER) {
                finder.step(!event.isShiftDown());
                event.consume();
            }
        });
    }

    @Override
    public Node node() {
        return node;
    }

    @Override
    public void orient(boolean upright) {
        // only across: top, bottom or floating (spec, 4.32)
    }

    /** {@code listener} runs when the bar closes itself (Escape), to hide it. */
    public void onClosed(Runnable listener) {
        closed = listener;
    }

    /** The bar was shown ({@code true}) or hidden; shown, it marks what is searched for in {@code document}. */
    public void shown(boolean isShown, ScriptDocument document) {
        if (!isShown) {
            hidden();
            return;
        }
        if (!open) {
            open = true;
            finder.follow(document);
            finder.search(false);
        }
    }

    /**
     * Strg+F: the field gets the focus, its text selected, for the search in {@code shown}, the script in front; a
     * selection within one line becomes what is searched for.
     */
    public void focus(ScriptDocument shown) {
        shown(true, shown);
        finder.follow(shown);
        Finder.selectionToSearch(shown).ifPresent(field::setText);
        field.requestFocus();
        field.selectAll();
        finder.search(true);
    }

    /** The dialog Suchen/Ersetzen opened ({@code true}) or closed: meanwhile the bar does not mark. */
    public void paused(boolean dialogOpen) {
        if (paused == dialogOpen) {
            return;
        }
        paused = dialogOpen;
        if (paused) {
            finder.clearMarks();
            showStatus();
        } else if (open) {
            finder.search(false); // marks again, the place selected in the dialog stays the current one
        }
    }

    /** Searches in {@code shown} from now on, the script in front. */
    public void follow(ScriptDocument shown) {
        finder.follow(shown);
    }

    /** The bar was hidden: the marks go, the editor gets the focus back, at the current place. */
    private void hidden() {
        if (!open) {
            return;
        }
        open = false;
        ScriptDocument document = finder.document();
        finder.clearMarks();
        showStatus();
        if (document != null) {
            document.requestFocus();
        }
    }

    private void close() {
        closed.run();
    }

    private TextSearch.Query query() {
        return new TextSearch.Query(field.getText(), matchCase.isSelected(), false, Set.of());
    }

    private void showStatus() {
        boolean marking = open && !paused;
        status.setText(marking ? finder.status() : "");
        status.pseudoClassStateChanged(NOTHING_FOUND, marking && finder.nothingFound());
    }
}
