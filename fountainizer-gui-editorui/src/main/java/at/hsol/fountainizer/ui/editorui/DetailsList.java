package at.hsol.fountainizer.ui.editorui;

import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * A list in the script details whose entries lead to a place in the script: the notes (spec, 4.19), the scenes
 * (4.25), the characters (4.26). A click on an entry chooses it, a plain grey mark, and goes there; so does Enter, in
 * the list reached with the Tab key. Pressing the mouse does nothing: the list would take the focus from the editor
 * until the click gives it back, and that flickers; the editor keeps the focus all along.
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
    private final StackPane node = new StackPane(list);

    /**
     * @param styleClass of the list, for its entries in editor.css
     * @param none       shown without entries: how to make one
     * @param entries    makes what a cell shows
     * @param chosen     goes to the entry clicked (or chosen with Enter)
     */
    DetailsList(String styleClass, String none, Supplier<Entry<T>> entries, Consumer<T> chosen) {
        Label placeholder = new Label(none);
        placeholder.setWrapText(true);
        placeholder.getStyleClass().add("details-none");
        list.setPlaceholder(placeholder);
        list.getStyleClass().addAll("details-list", styleClass);
        list.setCellFactory(view -> new Cell(entries.get(), chosen));
        node.addEventFilter(MouseEvent.MOUSE_PRESSED, event -> {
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

    /** The entries; the one chosen stays chosen if it is among them again. */
    void show(List<T> items) {
        T selected = list.getSelectionModel().getSelectedItem();
        list.getItems().setAll(items);
        if (selected != null && items.contains(selected)) {
            list.getSelectionModel().select(selected);
        }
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
