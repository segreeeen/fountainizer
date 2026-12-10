package at.hsol.fountainizer.ui.editorui.details;

import at.hsol.fountainizer.ui.editorui.common.MessageKey;
import at.hsol.fountainizer.ui.editorui.common.Messages;
import javafx.application.Platform;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.ObservableValue;
import javafx.collections.ObservableList;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * A list in the script details whose entries lead to a place in the script: the notes (spec, 4.19), the scenes
 * (4.25), the characters (4.26). A click on an entry chooses it, a plain grey mark, and goes there; so does Enter, in
 * the list reached with the Tab key. Pressing the mouse does nothing: the list would take the focus from the editor
 * until the click gives it back, and that flickers; the editor keeps the focus all along.
 * <p>
 * A field above the list filters it (spec, 4.27): only the entries that match what is typed, case ignored. Enter in
 * the field goes to the first of them, Escape empties it.
 * <p>
 * An entry may hold fields to type in (style class {@value #FORM}): pressing and clicking there is for the fields,
 * not for choosing the entry. A list can let several entries be chosen ({@link #chooseSeveral}).
 *
 * @param <T> what an entry shows
 */
public final class DetailsList<T> {

    /** What a cell shows: made once per cell, then filled with the entry it shows. */
    public interface Entry<T> {

        Node node();

        /** Shows {@code item}, the entry at {@code index}. */
        void show(T item, int index);
    }

    /** Style class of the part of an entry with fields to type in. */
    static final String FORM = "details-form";

    private final ListView<T> list = new ListView<>();
    /** Whether Ctrl+click and Shift+click choose several entries (spec, 4.36). */
    private boolean several;
    /** Where Shift+click chooses a range from. */
    private int anchor = -1;
    /** What stays the same of an entry when the list is shown anew, to keep it chosen. */
    private Function<T, Object> identity = item -> item;
    /** Around the list, to keep presses on its entries from it. */
    private final StackPane listPane = new StackPane(list);
    private final TextField filter = new TextField();
    private final VBox node = new VBox(filter, listPane);
    private final Label none;
    private final Label noMatch = new Label(Messages.get(MessageKey.DETAILS_FILTER_NONE));
    private final BiPredicate<T, String> matches;
    /** All entries, before the filter. */
    private List<T> all = List.of();

    /**
     * @param styleClass of the list, for its entries in editor.css
     * @param none       shown without entries: how to make one
     * @param entries    makes what a cell shows
     * @param chosen     goes to the entry clicked (or chosen with Enter)
     * @param matches    whether an entry matches what is typed in the filter (given in lower case, stripped)
     */
    public DetailsList(String styleClass, String none, Supplier<Entry<T>> entries, Consumer<T> chosen,
                BiPredicate<T, String> matches) {
        this.matches = matches;
        this.none = new Label(none);
        Stream.of(this.none, noMatch).forEach(placeholder -> {
            placeholder.setWrapText(true);
            placeholder.getStyleClass().add("details-none");
        });
        list.setPlaceholder(this.none);
        filter.setPromptText(Messages.get(MessageKey.DETAILS_FILTER));
        filter.getStyleClass().add("details-filter");
        filter.textProperty().addListener((observable, old, text) -> applyFilter());
        filter.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ESCAPE && !filter.getText().isEmpty()) {
                filter.clear();
                event.consume();
            } else if (event.getCode() == KeyCode.ENTER && !list.getItems().isEmpty()) {
                list.getSelectionModel().clearAndSelect(0);
                chosen.accept(list.getItems().getFirst());
                event.consume();
            } else if (event.getCode() == KeyCode.DOWN && !list.getItems().isEmpty()) {
                list.requestFocus(); // on to the entries, to choose one with the arrows and Enter
                list.getSelectionModel().clearAndSelect(0);
                event.consume();
            }
        });
        VBox.setVgrow(listPane, Priority.ALWAYS);
        node.getStyleClass().add("details-list-box");
        list.getStyleClass().addAll("details-list", styleClass);
        list.setCellFactory(view -> new Cell(entries.get(), chosen));
        listPane.addEventFilter(MouseEvent.MOUSE_PRESSED, event -> {
            if (event.getButton() == MouseButton.PRIMARY && onEntry(event) && !inForm(event)) {
                event.consume();
            }
        });
        list.setOnKeyPressed(event -> {
            T selected = list.getSelectionModel().getSelectedItem();
            if (event.getCode() == KeyCode.ENTER && selected != null) {
                chosen.accept(selected);
                event.consume();
            }
        });
    }

    public Node node() {
        return node;
    }

    /**
     * Lets Ctrl+click add an entry to those chosen or take it out, and Shift+click choose a range, without going
     * there; a plain click chooses one and goes there, as before (spec, 4.36).
     */
    void chooseSeveral() {
        several = true;
        list.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
    }

    /** The entries chosen, in the order of the list. */
    ObservableList<T> chosen() {
        return list.getSelectionModel().getSelectedItems();
    }

    /** What of an entry stays when the list is shown anew (e.g. a key), so a chosen entry stays chosen. */
    public void identifiedBy(Function<T, Object> identity) {
        this.identity = identity;
    }

    /** The entries, as far as the filter lets them through; the ones chosen stay chosen if they are among them. */
    public void show(List<T> items) {
        all = List.copyOf(items);
        applyFilter();
    }

    private void applyFilter() {
        String query = filter.getText().strip().toLowerCase(Locale.ROOT);
        List<T> shown = all.stream().filter(item -> query.isEmpty() || matches.test(item, query)).toList();
        list.setPlaceholder(all.isEmpty() ? none : noMatch);
        Set<Object> selected = new HashSet<>();
        list.getSelectionModel().getSelectedItems().forEach(item -> selected.add(identity.apply(item)));
        list.getItems().setAll(shown);
        IntStream.range(0, shown.size()).filter(i -> selected.contains(identity.apply(shown.get(i))))
                .forEach(i -> list.getSelectionModel().select(i));
    }

    /** Whether {@code text} contains the query (given in lower case), case ignored. */
    public static boolean contains(String text, String query) {
        return text != null && text.toLowerCase(Locale.ROOT).contains(query);
    }

    /**
     * Whether a numbered entry matches: a query of digits finds the entry with that number, any query an entry
     * whose text contains it.
     */
    static boolean numbered(int number, String text, String query) {
        return query.chars().allMatch(Character::isDigit) && Integer.toString(number).equals(query)
                || contains(text, query);
    }

    /**
     * Chooses the first entry that {@code which} accepts and scrolls to it, without going there; empties the filter
     * if it hides the entry.
     */
    void select(Predicate<T> which) {
        all.stream().filter(which).findFirst().ifPresent(this::chooseAndScrollTo);
    }

    private void chooseAndScrollTo(T item) {
        if (!list.getItems().contains(item)) {
            filter.clear();
        }
        Runnable choose = () -> {
            int index = list.getItems().indexOf(item);
            if (index >= 0) {
                list.getSelectionModel().clearAndSelect(index);
                list.scrollTo(index);
            }
        };
        choose.run();
        // the list may not be on the screen yet (its view was just chosen): choose and scroll again once it is
        whenShown(() -> Platform.runLater(choose));
    }

    /** Runs {@code then} now if the list is in a window, else as soon as it is put in one. */
    private void whenShown(Runnable then) {
        if (list.getScene() != null) {
            then.run();
            return;
        }
        list.sceneProperty().addListener(new ChangeListener<>() {
            @Override
            public void changed(ObservableValue<? extends Scene> observable,
                                Scene old, Scene scene) {
                if (scene != null) {
                    list.sceneProperty().removeListener(this);
                    then.run();
                }
            }
        });
    }

    /** Shows the entries again, for what they show that is not in them. */
    void refresh() {
        list.refresh();
    }

    /** Whether the mouse is in the part of an entry with fields to type in. */
    private static boolean inForm(MouseEvent event) {
        return withParents(event).filter(at -> at.getStyleClass().contains(FORM) || at instanceof ListCell<?>)
                .findFirst().map(at -> at.getStyleClass().contains(FORM)).orElse(false);
    }

    /** Whether the mouse is on an entry, not on the scroll bar or below the last entry. */
    private static boolean onEntry(MouseEvent event) {
        return withParents(event).filter(ListCell.class::isInstance).map(ListCell.class::cast).findFirst()
                .map(cell -> !cell.isEmpty()).orElse(false);
    }

    /** The node under the mouse, then its parent, and so on up. */
    private static Stream<Node> withParents(MouseEvent event) {
        return Stream.iterate(event.getPickResult().getIntersectedNode(), Objects::nonNull, Node::getParent);
    }

    private final class Cell extends ListCell<T> {

        private final Entry<T> entry;

        Cell(Entry<T> entry, Consumer<T> chosen) {
            this.entry = entry;
            setPrefWidth(0); // as wide as the list, never wider: long texts wrap or end with "…"
            setOnMouseClicked(event -> {
                if (isEmpty() || getItem() == null || event.getButton() != MouseButton.PRIMARY || inForm(event)) {
                    return;
                }
                var selection = list.getSelectionModel();
                if (several && event.isShortcutDown()) {
                    if (selection.isSelected(getIndex())) {
                        selection.clearSelection(getIndex());
                    } else {
                        selection.select(getIndex());
                    }
                    anchor = getIndex();
                } else if (several && event.isShiftDown() && anchor >= 0) {
                    selection.clearSelection();
                    selection.selectRange(Math.min(anchor, getIndex()), Math.max(anchor, getIndex()) + 1);
                } else {
                    selection.clearAndSelect(getIndex());
                    anchor = getIndex();
                    chosen.accept(getItem());
                }
            });
        }

        @Override
        protected void updateItem(T item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                setGraphic(null);
                return;
            }
            entry.show(item, getIndex());
            setGraphic(entry.node());
        }
    }
}
