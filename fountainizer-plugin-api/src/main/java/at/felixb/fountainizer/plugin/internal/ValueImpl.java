package at.felixb.fountainizer.plugin.internal;

import at.felixb.fountainizer.plugin.Registration;
import at.felixb.fountainizer.plugin.Value;

import java.util.Objects;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * What every value is: a recipe the editor opens in each {@link Scope} it is shown in. The kinds are a constant, a
 * variable, a source of the editor, and the computations {@code map} and {@code flatMap}.
 *
 * @param <T> the type of the value
 */
public abstract sealed class ValueImpl<T> implements Value<T>
        permits ConstantValue, VariableImpl, ScopedValue, MappedValue, FlatMappedValue {

    /**
     * The thread of the plugin the value belongs to: computations and listeners of the plugin run there. Null for a
     * constant, which computes nothing later.
     */
    private final Executor owner;

    ValueImpl(Executor owner) {
        this.owner = owner;
    }

    Executor owner() {
        return owner;
    }

    /** Whether the value can be different in each place, such as the script selected in a window. */
    abstract boolean dependsOnScope();

    /** The place where a plugin reads the value with {@code get()}: the window in front. */
    abstract Scope front();

    /** A new instance of the value in {@code scope}; the scope keeps it, unless {@link #hasOwnLive()}. */
    abstract Live<T> open(Scope scope);

    /**
     * Whether the value keeps its one instance itself, as a variable or a constant does: then no scope needs to keep
     * it, and it goes when nobody uses the value any more, such as the parser result of a closed script.
     */
    boolean hasOwnLive() {
        return false;
    }

    @Override
    public Registration onChange(Consumer<? super T> listener) {
        Objects.requireNonNull(listener);
        return front().live(this).listen(false, value -> owner.execute(() -> listener.accept(value)));
    }

    @Override
    public <R> Value<R> map(Function<? super T, ? extends R> compute) {
        return new MappedValue<>(this, Objects.requireNonNull(compute));
    }

    @Override
    public <R> Value<R> flatMap(Function<? super T, ? extends Value<? extends R>> choose) {
        return new FlatMappedValue<>(this, Objects.requireNonNull(choose));
    }
}
