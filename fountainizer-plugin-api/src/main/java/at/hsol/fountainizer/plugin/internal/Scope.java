package at.hsol.fountainizer.plugin.internal;

import at.hsol.fountainizer.plugin.Value;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * A place where values are shown: a window, the bar under one editor, or the window in front, where a plugin reads
 * them with {@code get()}. The editor makes one per place and closes it when the place goes away. Each value has one
 * {@link Live} instance per scope, made when it is first asked for; a value that is the same everywhere, such as a
 * variable, has one instance in {@link #GLOBAL} only.
 */
public final class Scope {

    /** For the values that are the same in every place; never closed. */
    public static final Scope GLOBAL = new Scope("global");

    private final Object context;
    private final Map<ValueImpl<?>, Live<?>> lives = new IdentityHashMap<>();
    private boolean closed;

    /** @param context what the place is, for the editor's sources ({@link ScopedSource}) */
    public Scope(Object context) {
        this.context = Objects.requireNonNull(context);
    }

    public Object context() {
        return context;
    }

    /** {@code value} as it is in this place. */
    @SuppressWarnings("unchecked")
    public synchronized <T> Live<T> live(Value<T> value) {
        ValueImpl<T> recipe = (ValueImpl<T>) value; // the only kind of value there is: Value is sealed
        if (recipe.hasOwnLive()) {
            return recipe.open(this); // never closed by a scope: a variable outlives the places it is shown in
        }
        if (this != GLOBAL && !recipe.dependsOnScope()) {
            return GLOBAL.live(value);
        }
        if (closed) {
            throw new IllegalStateException("The scope " + context + " is closed");
        }
        Live<T> live = (Live<T>) lives.get(recipe);
        if (live == null) {
            live = recipe.open(this);
            lives.put(recipe, live);
        }
        return live;
    }

    /** The place is gone: its instances stop following their sources. */
    public void close() {
        List<Live<?>> all;
        synchronized (this) {
            if (this == GLOBAL) {
                return;
            }
            closed = true;
            all = List.copyOf(lives.values());
            lives.clear();
        }
        all.forEach(Live::close);
    }

    @Override
    public String toString() {
        return "Scope[" + context + "]";
    }
}
