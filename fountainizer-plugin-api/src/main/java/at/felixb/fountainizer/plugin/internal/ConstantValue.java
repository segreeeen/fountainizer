package at.felixb.fountainizer.plugin.internal;

import at.felixb.fountainizer.plugin.Registration;
import at.felixb.fountainizer.plugin.Value;

import java.util.function.Consumer;
import java.util.function.Function;

/**
 * A value that never changes ({@code Value.of}). Computations on it run at once, on the thread of the plugin that
 * asks for them, and give constants again: a constant never runs plugin code later.
 */
final class ConstantValue<T> extends ValueImpl<T> {

    private final T value;

    ConstantValue(T value) {
        super(null);
        this.value = value;
    }

    @Override
    public T get() {
        return value;
    }

    @Override
    public Registration onChange(Consumer<? super T> listener) {
        return Registration.NONE;
    }

    @Override
    public <R> Value<R> map(Function<? super T, ? extends R> compute) {
        return new ConstantValue<>(compute.apply(value));
    }

    @Override
    @SuppressWarnings("unchecked")
    public <R> Value<R> flatMap(Function<? super T, ? extends Value<? extends R>> choose) {
        return (Value<R>) choose.apply(value); // only read, so a value of a subtype is fine
    }

    @Override
    boolean dependsOnScope() {
        return false;
    }

    @Override
    boolean hasOwnLive() {
        return true;
    }

    @Override
    Scope front() {
        return Scope.GLOBAL;
    }

    @Override
    Live<T> open(Scope scope) {
        return Live.known(value);
    }
}
