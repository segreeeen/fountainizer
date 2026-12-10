package at.hsol.fountainizer.plugin.internal;

import at.hsol.fountainizer.plugin.Registration;
import at.hsol.fountainizer.plugin.Value;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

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
    /**
     * Whether the scope keeps every value itself, also those that are the same everywhere, instead of leaving them
     * to {@link #GLOBAL}: see {@link #part()}.
     */
    private final boolean keepsAll;
    private final Map<ValueImpl<?>, Live<?>> lives = new IdentityHashMap<>();
    /** What is closed together with the scope ({@link #closeWith}), such as its parts; by identity. */
    private final Set<Registration> closing = Collections.newSetFromMap(new IdentityHashMap<>());
    private boolean closed;

    /** @param context what the place is, for the editor's sources ({@link ScopedSource}) */
    public Scope(Object context) {
        this(context, false);
    }

    private Scope(Object context, boolean keepsAll) {
        this.context = Objects.requireNonNull(context);
        this.keepsAll = keepsAll;
    }

    /**
     * A scope for a part of this place that can go before the place does, such as a component of a plugin that is
     * built anew when a value changes. It has the same context, but keeps every value it is asked for itself, also
     * those that are the same everywhere, and stops them when it is closed. The values of such a part are often new
     * for each build ({@code map} in the plugin's code); kept in {@link #GLOBAL}, they would never go away.
     */
    public Scope part() {
        Scope part = new Scope(context, true);
        Registration closingPart = part::close;
        closeWith(closingPart);
        part.closeWith(() -> forget(closingPart)); // a part closed by itself is not kept until this one closes
        return part;
    }

    /**
     * Closes {@code registration} when this scope is closed, or at once if it is closed already. The editor uses it
     * for what follows a value from outside the scope, such as a variable, which the scope cannot stop by itself.
     */
    public void closeWith(Registration registration) {
        Objects.requireNonNull(registration);
        boolean alreadyClosed;
        synchronized (this) {
            alreadyClosed = closed;
            if (!closed) {
                closing.add(registration);
            }
        }
        if (alreadyClosed) {
            registration.close();
        }
    }

    private synchronized void forget(Registration registration) {
        closing.remove(registration);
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
        if (this != GLOBAL && !keepsAll && !recipe.dependsOnScope()) {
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
        List<Registration> others;
        synchronized (this) {
            if (this == GLOBAL || closed) {
                return;
            }
            closed = true;
            all = List.copyOf(lives.values());
            lives.clear();
            others = List.copyOf(closing);
            closing.clear();
        }
        others.forEach(Registration::close);
        all.forEach(Live::close);
    }

    @Override
    public String toString() {
        return "Scope[" + context + "]";
    }
}
