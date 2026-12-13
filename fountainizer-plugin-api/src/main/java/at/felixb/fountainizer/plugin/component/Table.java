package at.felixb.fountainizer.plugin.component;

import at.felixb.fountainizer.plugin.Value;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * A table: rows of things, and columns with a heading and a text for each row. A click on a heading
 * sorts by that column (numbers as numbers); a row can be selected. It follows {@code rows}.
 *
 * <pre>{@code
 * Table.of(people)
 *         .withColumn("Name", Person::name)
 *         .withColumn("Lines", person -> Integer.toString(person.lines()))
 *         .withOnSelect(person -> showDetails(person));
 * }</pre>
 *
 * @param <T> what a row is
 */
public final class Table<T> implements Component {

    /** One row as the editor shows it: the thing, and the text of each column. */
    public static final class Row<T> {

        private final T item;
        private final List<String> cells;

        private Row(T item, List<String> cells) {
            this.item = item;
            this.cells = cells;
        }

        /** The thing this row shows. */
        public T item() {
            return item;
        }

        /** The texts, one for each column; null is shown as empty. */
        public List<String> cells() {
            return cells;
        }
    }

    private final Value<List<T>> items;
    private final List<String> headings;
    private final List<Function<? super T, String>> cells;
    /** The rows with their texts, computed on the plugin's thread. */
    private final Value<List<Row<T>>> rows;
    private final Consumer<? super T> onSelect;

    private Table(Value<List<T>> items, List<String> headings, List<Function<? super T, String>> cells,
                  Consumer<? super T> onSelect) {
        this.items = items;
        this.headings = headings;
        this.cells = cells;
        this.onSelect = onSelect;
        // made here, on the plugin's thread: so the texts of fixed rows are computed there, not by the editor
        this.rows = items.map(list -> list.stream()
                .map(item -> new Row<T>(item, cells.stream().map(cell -> (String) cell.apply(item)).toList()))
                .toList());
    }

    /**
     * A table with a row for each of {@code rows}, following them when they change; the columns come with
     * {@link #withColumn}.
     */
    public static <T> Table<T> of(Value<List<T>> rows) {
        return new Table<>(Objects.requireNonNull(rows), List.of(), List.of(), null);
    }

    /** A table with a row for each of {@code rows}, which do not change; the columns come with {@link #withColumn}. */
    public static <T> Table<T> of(List<T> rows) {
        return of(Value.of(Components.listOf(rows)));
    }

    /**
     * The same, with one more column at the right: {@code heading} above it, and the text {@code cell} gives for a
     * row. {@code cell} runs on the plugin's thread, for every row whenever the rows change.
     */
    public Table<T> withColumn(String heading, Function<? super T, String> cell) {
        List<String> moreHeadings = new ArrayList<>(headings);
        moreHeadings.add(Objects.requireNonNull(heading));
        List<Function<? super T, String>> moreCells = new ArrayList<>(cells);
        moreCells.add(Objects.requireNonNull(cell));
        return new Table<>(items, List.copyOf(moreHeadings), List.copyOf(moreCells), onSelect);
    }

    /** The same, calling {@code onSelect} on the plugin's thread with the row the user selects. */
    public Table<T> withOnSelect(Consumer<? super T> onSelect) {
        return new Table<>(items, headings, cells, Objects.requireNonNull(onSelect));
    }

    /** The headings of the columns, from left to right. */
    public List<String> headings() {
        return headings;
    }

    /** The rows with the text of each column; null is shown as an empty table. */
    public Value<List<Row<T>>> rows() {
        return rows;
    }

    /** What is called with the row the user selects, if anything. */
    public Optional<Consumer<? super T>> onSelect() {
        return Optional.ofNullable(onSelect);
    }
}
