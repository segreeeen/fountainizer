package at.felixb.fountainizer.plugin.component;

import at.felixb.fountainizer.plugin.Value;
import at.felixb.fountainizer.plugin.action.Action;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * A list of {@link Item}s like the editor's own lists of scenes and characters: with a field above
 * it to filter, a click to go to an entry, the keyboard, and a context menu. It follows {@code items}.
 *
 * <pre>{@code
 * ItemList.of(sounds).withPlaceholder("No sounds in this script").withItemActions(removeSound)
 * }</pre>
 */
public final class ItemList implements Component {

    private final Value<List<Item>> items;
    private final String placeholder;
    private final List<Action> itemActions;

    private ItemList(Value<List<Item>> items, String placeholder, List<Action> itemActions) {
        this.items = Objects.requireNonNull(items);
        this.placeholder = placeholder;
        this.itemActions = itemActions;
    }

    /** A list of {@code items}, following them when they change. */
    public static ItemList of(Value<List<Item>> items) {
        return new ItemList(items, null, List.of());
    }

    /** A list of {@code items} that does not change. */
    public static ItemList of(List<Item> items) {
        return of(Value.of(Components.listOf(items)));
    }

    /** The same, with {@code placeholder} shown while the list is empty, such as how to make an entry. */
    public ItemList withPlaceholder(String placeholder) {
        return new ItemList(items, Objects.requireNonNull(placeholder), itemActions);
    }

    /**
     * The same, with {@code actions} in the context menu of an entry. They run on the plugin's thread with the
     * entry in {@code ActionContext.item()}; one whose {@code enabledWhen} is false for it does nothing. They do not
     * need to be registered with {@code Actions.register}; their places and shortcuts do not count here.
     *
     * @throws IllegalArgumentException if an action has no {@code onRun}
     */
    public ItemList withItemActions(Action... actions) {
        List<Action> list = Components.listOf(actions);
        list.stream().filter(action -> action.onRun().isEmpty()).findFirst().ifPresent(action -> {
            throw new IllegalArgumentException("An entry's action runs with onRun; " + action.id() + " has none");
        });
        return new ItemList(items, placeholder, list);
    }

    /** The entries; null is shown as an empty list. */
    public Value<List<Item>> items() {
        return items;
    }

    /** What is shown while the list is empty, if anything. */
    public Optional<String> placeholder() {
        return Optional.ofNullable(placeholder);
    }

    /** The actions shown when an entry is right-clicked. */
    public List<Action> itemActions() {
        return itemActions;
    }
}
