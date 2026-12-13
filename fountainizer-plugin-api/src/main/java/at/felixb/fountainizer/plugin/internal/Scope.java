package at.felixb.fountainizer.plugin.internal;

import at.felixb.fountainizer.plugin.Registration;
import at.felixb.fountainizer.plugin.Value;
import at.felixb.fountainizer.plugin.Variable;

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
    /**
     * For a draft ({@link #draft()}) and its parts: the value each setting has here, until {@link #commit()}; null
     * for any other scope.
     */
    private final Map<VariableImpl<?>, Live<?>> drafts;
    private final Map<ValueImpl<?>, Live<?>> lives = new IdentityHashMap<>();
    /** What is closed together with the scope ({@link #closeWith}), such as its parts; by identity. */
    private final Set<Registration> closing = Collections.newSetFromMap(new IdentityHashMap<>());
    private boolean closed;

    /** @param context what the place is, for the editor's sources ({@link ScopedSource}) */
    public Scope(Object context) {
        this(context, false, null);
    }

    private Scope(Object context, boolean keepsAll, Map<VariableImpl<?>, Live<?>> drafts) {
        this.context = Objects.requireNonNull(context);
        this.keepsAll = keepsAll;
        this.drafts = drafts;
    }

    /**
     * A scope for a part of this place that can go before the place does, such as a component of a plugin that is
     * built anew when a value changes. It has the same context, but keeps every value it is asked for itself, also
     * those that are the same everywhere, and stops them when it is closed. The values of such a part are often new
     * for each build ({@code map} in the plugin's code); kept in {@link #GLOBAL}, they would never go away.
     */
    public Scope part() {
        return part(drafts);
    }

    /**
     * A part, such as a settings tab or a dialog, that holds back changes to settings until {@link #commit()}: in it,
     * each setting starts with its value now, and what is shown follows the setting as it is here. Changes to it
     * through {@link #set} stay here. Its own parts share this.
     */
    public Scope draft() {
        return part(new IdentityHashMap<>());
    }

    private Scope part(Map<VariableImpl<?>, Live<?>> partDrafts) {
        Scope part = new Scope(context, true, partDrafts);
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
        if (drafts != null && recipe instanceof VariableImpl<T> variable && variable.isSetting()) {
            return draftOf(variable);
        }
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

    /**
     * Changes {@code variable}: in a draft, a setting only here, until {@link #commit()}; anything else at once.
     */
    public <T> void set(Variable<T> variable, T value) {
        if (drafts != null && variable instanceof VariableImpl<T> impl && impl.isSetting()) {
            draftOf(impl).publish(value);
        } else {
            variable.set(value);
        }
    }

    /** Gives the settings the values they have in this draft, those that were changed here. */
    @SuppressWarnings("unchecked")
    public void commit() {
        if (drafts == null) {
            return;
        }
        Map<VariableImpl<?>, Live<?>> changed;
        synchronized (drafts) {
            changed = Map.copyOf(drafts);
        }
        changed.forEach((variable, draft) -> {
            if (!Objects.equals(variable.get(), draft.value())) {
                ((VariableImpl<Object>) variable).set(draft.value());
            }
        });
    }

    /**
     * Whether a setting has a value in this draft that differs from the value it has now, so that {@link #commit()}
     * would change it; never for a scope that is no draft.
     */
    public boolean changed() {
        if (drafts == null) {
            return false;
        }
        Map<VariableImpl<?>, Live<?>> held;
        synchronized (drafts) {
            held = Map.copyOf(drafts);
        }
        return held.entrySet().stream().anyMatch(entry -> !Objects.equals(entry.getKey().get(),
                entry.getValue().value()));
    }

    @SuppressWarnings("unchecked")
    private <T> Live<T> draftOf(VariableImpl<T> variable) {
        synchronized (drafts) { // shared with the parts of the draft
            return (Live<T>) drafts.computeIfAbsent(variable, setting -> Live.known(variable.get()));
        }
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
