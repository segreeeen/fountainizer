package at.felixb.fountainizer.plugin.internal;

import at.felixb.fountainizer.plugin.Registration;

import java.util.function.Consumer;

/**
 * A source of the editor in one {@link Scope}, such as the parser result of the script selected in a window. The
 * editor implements it.
 *
 * @param <T> the type of the value
 */
@FunctionalInterface
public interface ScopedSource<T> {

    /**
     * Starts following: {@code publish} gets the value at once, then every new value, from any thread. Closing the
     * returned registration stops it.
     */
    Registration start(Consumer<? super T> publish);
}
