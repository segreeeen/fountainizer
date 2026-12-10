package at.hsol.fountainizer.plugin.internal;

import at.hsol.fountainizer.plugin.Variable;

import java.util.concurrent.Executor;

/** A variable of a plugin: the same in every place, changed from any thread. */
public final class VariableImpl<T> extends ValueImpl<T> implements Variable<T> {

    private final Live<T> live;

    VariableImpl(Executor owner, T initialValue) {
        super(owner);
        live = Live.known(initialValue);
    }

    @Override
    public T get() {
        return live.value();
    }

    @Override
    public void set(T value) {
        live.publish(value);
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
        return live;
    }
}
