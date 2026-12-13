package at.felixb.fountainizer.plugin.internal;

import at.felixb.fountainizer.plugin.Value;
import at.felixb.fountainizer.plugin.Variable;

import java.util.Objects;
import java.util.concurrent.Executor;
import java.util.function.Function;

/** Makes the values: the constants of {@code Value.of}, and for the editor the variables and its sources. */
public final class Values {

    private Values() {
    }

    public static <T> Value<T> constant(T value) {
        return new ConstantValue<>(value);
    }

    /** A variable of the plugin whose thread is {@code owner}. */
    public static <T> Variable<T> variable(Executor owner, T initialValue) {
        return new VariableImpl<>(Objects.requireNonNull(owner), initialValue, false);
    }

    /**
     * A setting of the plugin whose thread is {@code owner}: a variable that a settings tab or a dialog holds back
     * until the user presses OK ({@link Scope#draft()}).
     */
    public static <T> Variable<T> setting(Executor owner, T initialValue) {
        return new VariableImpl<>(Objects.requireNonNull(owner), initialValue, true);
    }

    /**
     * A source of the editor that is different in each place, for the plugin whose thread is {@code owner}.
     *
     * @param front   where the plugin reads it with {@code get()}: the window in front
     * @param sources the source in each place
     */
    public static <T> Value<T> scoped(Executor owner, Scope front, Function<Scope, ScopedSource<T>> sources) {
        return new ScopedValue<>(Objects.requireNonNull(owner), Objects.requireNonNull(front),
                Objects.requireNonNull(sources));
    }
}
