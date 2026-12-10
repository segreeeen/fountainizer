package at.hsol.fountainizer.plugin;

import at.hsol.fountainizer.plugin.internal.ValueImpl;
import at.hsol.fountainizer.plugin.internal.Values;

import java.util.function.Consumer;
import java.util.function.Function;

/**
 * A value that can change, and that the editor and the plugin can watch (spec 6.4). Building blocks that get a
 * {@code Value}, such as the text in the bar under the editor or the check mark of a menu entry, follow it by
 * themselves.
 * <p>
 * Values come from the editor: from {@link PluginContext#createVariable}, from the settings, from sources such as the
 * parser result of the selected script, and from {@link #of}. A value of the editor, such as the selected script,
 * stands for something different in each window: shown in a window, it is the one of that window; read with
 * {@link #get()}, it is the one of the window in front. A plugin cannot implement this interface itself.
 *
 * @param <T> the type of the value
 */
public sealed interface Value<T> permits Variable, ValueImpl {

    /**
     * The current value; for a value of the editor, in the window in front. Can be called from any thread except the
     * editor's own. A value made with {@link #map} computes it again on each call.
     */
    T get();

    /**
     * Calls {@code listener} with the new value every time the value changes, in the window in front. The listener
     * runs on the plugin's thread (spec 6.2). Closing the returned registration stops it.
     */
    Registration onChange(Consumer<? super T> listener);

    /**
     * A value computed from this one, for example the text "1234 words" from the parser result of a script.
     * {@code compute} runs on the plugin's thread every time this value changes, in each window where the result is
     * shown; building blocks that show the result follow it.
     *
     * <pre>{@code
     * Value<String> words = parserResult.map(result -> result.map(r -> count(r) + " words").orElse(""));
     * }</pre>
     */
    <R> Value<R> map(Function<? super T, ? extends R> compute);

    /**
     * A value that follows another value chosen by this one. Use it when this value only says <em>which</em> value to
     * show, for example: the selected script decides which session's list of people the view shows. The result
     * changes when this value changes, and when the value it currently follows changes. {@code choose} runs on the
     * plugin's thread.
     */
    <R> Value<R> flatMap(Function<? super T, ? extends Value<? extends R>> choose);

    /** A value that never changes, for places that take a {@code Value} where the plugin has a fixed one. */
    static <T> Value<T> of(T constant) {
        return Values.constant(constant);
    }
}
