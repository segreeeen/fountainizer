package at.felixb.fountainizer.plugin.internal;

import at.felixb.fountainizer.plugin.Variable;

import java.util.concurrent.Executor;

/** A variable of a plugin: the same in every place, changed from any thread. */
public final class VariableImpl<T> extends ValueImpl<T> implements Variable<T> {

    private final Live<T> live;
    /** Whether it is a setting, which a settings tab or a dialog holds back until OK ({@link Scope#draft()}). */
    private final boolean setting;

    VariableImpl(Executor owner, T initialValue, boolean setting) {
        super(owner);
        live = Live.known(initialValue);
        this.setting = setting;
    }

    boolean isSetting() {
        return setting;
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
