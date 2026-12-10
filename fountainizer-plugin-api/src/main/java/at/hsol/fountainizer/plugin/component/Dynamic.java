package at.hsol.fountainizer.plugin.component;

import at.hsol.fountainizer.plugin.Value;

import java.util.Objects;
import java.util.function.Function;

/**
 * A part whose structure follows a value (spec 7.8): when the value changes, the part is built anew, such as one row
 * for each person in a session. For a text or a color that changes, give the building block a {@link Value}
 * instead; that is cheaper.
 *
 * <pre>{@code
 * Dynamic.of(people, list -> Column.of(list.stream().map(this::participant).toList()))
 * }</pre>
 */
public final class Dynamic implements Component {

    private final Value<Component> content;

    private Dynamic(Value<Component> content) {
        this.content = content;
    }

    /** {@code build} runs on the plugin's thread whenever {@code value} changes. */
    public static <T> Dynamic of(Value<T> value, Function<? super T, ? extends Component> build) {
        Objects.requireNonNull(build);
        return new Dynamic(Objects.requireNonNull(value).map(build::apply));
    }

    /** The part as it is now; null shows nothing. */
    public Value<Component> content() {
        return content;
    }
}
