package at.hsol.fountainizer.ui.editorui;

import javafx.application.Platform;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.ObservableValue;
import javafx.scene.Scene;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * A list in the script details whose entries lead to a place in the script: the notes (spec, 4.19), the scenes
 * (4.25), the characters (4.26). A click on an entry chooses it, a plain grey mark, and goes there; so does Enter, in
 * the list reached with the Tab key. Pressing the mouse does nothing: the list would take the focus from the editor
 * until the click gives it back, and that flickers; the editor keeps the focus all along.
 * <p>
 * A field above the list filters it (spec, 4.27): only the entries that match what is typed, case ignored. Enter in
 * the field goes to the first of them, Escape empties it.
 *
 * @param <T> what an entry shows
 */
final class DetailsList<T> {

    /** What a cell shows: made once per cell, then filled with the entry it shows. */
    interface Entry<T> {

        Node node();

        /** Shows {@code item}, the entry at {@code index}. */
        void show(T item, int index);
    }

    private final ListView<T> list = new ListView<>();
    /** Around the list, to keep presses on its entries from it. */
    private final StackPane listPane = new StackPane(list);
    private final TextField filter = new TextField();
    private final VBox node = new VBox(filter, listPane);
    private final Label none;
    private final Label noMatch = new Label(Messages.get("details.filter.none"));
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
    DetailsList(String styleClass, String none, Supplier<Entry<T>> entries, Consumer<T> chosen,
                BiPredicate<T, String> matches) {
        this.matches = matches;
        this.none = new Label(none);
        for (Label placeholder : List.of(this.none, noMatch)) {
            placeholder.setWrapText(true);
            placeholder.getStyleClass().add("details-none");
        }
        list.setPlaceholder(this.none);
        filter.setPromptText(Messages.get("details.filter"));
        filter.getStyleClass().add("details-filter");
        filter.textProperty().addListener((observable, old, text) -> applyFilter());
        filter.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ESCAPE && !filter.getText().isEmpty()) {
                filter.clear();
                event.consume();
            } else if (event.getCode() == KeyCode.ENTER && !list.getItems().isEmpty()) {
                list.getSelectionModel().select(0);
                chosen.accept(list.getItems().getFirst());
                event.consume();
            } else if (event.getCode() == KeyCode.DOWN && !list.getItems().isEmpty()) {
                list.requestFocus(); // on to the entries, to choose one with the arrows and Enter
                list.getSelectionModel().select(0);
                event.consume();
            }
        });
        VBox.setVgrow(listPane, Priority.ALWAYS);
        node.getStyleClass().add("details-list-box");
        list.getStyleClass().addAll("details-list", styleClass);
        list.setCellFactory(view -> new Cell(entries.get(), chosen));
        listPane.addEventFilter(MouseEvent.MOUSE_PRESSED, event -> {
            if (event.getButton() == MouseButton.PRIMARY && onEntry(event)) {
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

    Node node() {
        return node;
    }

    /** The entries, as far as the filter lets them through; the one chosen stays chosen if it is among them. */
    void show(List<T> items) {
        all = List.copyOf(items);
        applyFilter();
    }

    private void applyFilter() {
        String query = filter.getText().strip().toLowerCase(Locale.ROOT);
        List<T> shown = new ArrayList<>();
        for (T item : all) {
            if (query.isEmpty() || matches.test(item, query)) {
                shown.add(item);
            }
        }
        list.setPlaceholder(all.isEmpty() ? none : noMatch);
        T selected = list.getSelectionModel().getSelectedItem();
        list.getItems().setAll(shown);
        if (selected != null && shown.contains(selected)) {
            list.getSelectionModel().select(selected);
        }
    }

    /** Whether {@code text} contains the query (given in lower case), case ignored. */
    static boolean contains(String text, String query) {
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
        T item = all.stream().filter(which).findFirst().orElse(null);
        if (item == null) {
            return;
        }
        if (!list.getItems().contains(item)) {
            filter.clear();
        }
        Runnable choose = () -> {
            int index = list.getItems().indexOf(item);
            if (index >= 0) {
                list.getSelectionModel().select(index);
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

    /** Whether the mouse is on an entry, not on the scroll bar or below the last entry. */
    private static boolean onEntry(MouseEvent event) {
        for (Node at = event.getPickResult().getIntersectedNode(); at != null; at = at.getParent()) {
            if (at instanceof ListCell<?> cell) {
                return !cell.isEmpty();
            }
        }
        return false;
    }

    private final class Cell extends ListCell<T> {

        private final Entry<T> entry;

        Cell(Entry<T> entry, Consumer<T> chosen) {
            this.entry = entry;
            setPrefWidth(0); // as wide as the list, never wider: long texts wrap or end with "…"
            setOnMouseClicked(event -> {
                if (!isEmpty() && getItem() != null && event.getButton() == MouseButton.PRIMARY) {
                    list.getSelectionModel().select(getIndex());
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
