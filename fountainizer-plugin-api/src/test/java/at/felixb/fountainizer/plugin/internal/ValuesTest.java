package at.felixb.fountainizer.plugin.internal;

import at.felixb.fountainizer.plugin.Registration;
import at.felixb.fountainizer.plugin.Value;
import at.felixb.fountainizer.plugin.Variable;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ValuesTest {

    /** The plugin's thread: work waits until the test runs it. */
    private static final class PluginThread implements Executor {

        private final Queue<Runnable> waiting = new ArrayDeque<>();

        @Override
        public void execute(Runnable work) {
            waiting.add(work);
        }

        int runAll() {
            int count = 0;
            while (!waiting.isEmpty()) {
                waiting.remove().run();
                count++;
            }
            return count;
        }
    }

    /** A source of the editor: its value in each window, set by the test. */
    private static final class WindowSource {

        private final Map<Object, String> values = new HashMap<>();
        private final Map<Object, List<Consumer<? super String>>> publishers = new HashMap<>();

        ScopedSource<String> in(Scope scope) {
            return publish -> {
                publishers.computeIfAbsent(scope.context(), window -> new ArrayList<>()).add(publish);
                publish.accept(values.getOrDefault(scope.context(), ""));
                return () -> publishers.get(scope.context()).remove(publish);
            };
        }

        void set(Object window, String value) {
            values.put(window, value);
            publishers.getOrDefault(window, List.of()).forEach(publish -> publish.accept(value));
        }

        int followers(Object window) {
            return publishers.getOrDefault(window, List.of()).size();
        }
    }

    private final PluginThread plugin = new PluginThread();
    private final Scope front = new Scope("front");
    private final Scope first = new Scope("first");
    private final Scope second = new Scope("second");
    private final WindowSource titles = new WindowSource();
    private final Value<String> title = Values.scoped(plugin, front, titles::in);

    @Test
    void aMappedValueIsComputedOnThePluginsThreadInEachWindow() {
        titles.set("first", "Akt 1");
        titles.set("second", "Finale");
        Value<Integer> length = title.map(String::length);

        Live<Integer> inFirst = first.live(length);
        Live<Integer> inSecond = second.live(length);
        assertFalse(inFirst.isKnown()); // not on the thread that shows it

        plugin.runAll();
        assertEquals(5, inFirst.value());
        assertEquals(6, inSecond.value());

        titles.set("first", "Akt 12");
        plugin.runAll();
        assertEquals(6, inFirst.value());
        assertEquals(6, inSecond.value());
    }

    @Test
    void onlyTheNewestValueIsComputed() {
        List<String> computed = new ArrayList<>();
        Value<String> upper = title.map(text -> {
            computed.add(text);
            return text.toUpperCase();
        });
        Live<String> shown = first.live(upper);
        plugin.runAll();

        titles.set("first", "a");
        titles.set("first", "ab");
        titles.set("first", "abc");
        assertEquals(1, plugin.runAll());

        assertEquals(List.of("", "abc"), computed);
        assertEquals("ABC", shown.value());
    }

    @Test
    void theValueInAPlaceIsMadeOnceAndClosingThePlaceStopsIt() {
        Value<Integer> length = title.map(String::length);

        assertTrue(first.live(length) == first.live(length));
        assertEquals(1, titles.followers("first"));

        first.close();
        assertEquals(0, titles.followers("first"));
    }

    @Test
    void aVariableIsTheSameEverywhereAndItsComputationsTooAreMadeOnce() {
        Variable<Integer> count = Values.variable(plugin, 1);
        Value<String> text = count.map(number -> number + " Personen");

        assertTrue(first.live(text) == second.live(text));
        plugin.runAll();
        count.set(3);
        plugin.runAll();

        assertEquals("3 Personen", second.live(text).value());
        assertEquals("3 Personen", text.get());
    }

    @Test
    void thePluginHearsOfChangesOnItsThreadInTheWindowInFront() {
        List<String> heard = new ArrayList<>();
        Registration listening = title.onChange(heard::add);

        titles.set("first", "Akt 1");
        titles.set("front", "Prolog");
        assertEquals(List.of(), heard); // not yet: on the plugin's thread
        plugin.runAll();
        assertEquals(List.of("Prolog"), heard);

        listening.close();
        titles.set("front", "Epilog");
        plugin.runAll();
        assertEquals(List.of("Prolog"), heard);
        assertEquals("Epilog", title.get());
    }

    @Test
    void aFlatMappedValueFollowsTheValueItChooses() {
        Map<String, Variable<Integer>> people = Map.of(
                "Akt 1", Values.variable(plugin, 2), "Finale", Values.variable(plugin, 5));
        Value<Integer> peopleOfScript = title.flatMap(text -> people.getOrDefault(text, Values.variable(plugin, 0)));
        titles.set("first", "Akt 1");

        Live<Integer> shown = first.live(peopleOfScript);
        plugin.runAll();
        assertEquals(2, shown.value());

        people.get("Akt 1").set(3);
        assertEquals(3, shown.value());

        titles.set("first", "Finale");
        plugin.runAll();
        assertEquals(5, shown.value());

        people.get("Akt 1").set(4); // no longer followed
        assertEquals(5, shown.value());
    }

    @Test
    void aPartKeepsEvenValuesThatAreTheSameEverywhereAndStopsThemWithItself() {
        Variable<Integer> count = Values.variable(plugin, 1);
        Value<String> text = count.map(number -> number + " Personen");
        Scope part = first.part();

        Live<String> inPart = part.live(text);
        plugin.runAll();
        assertEquals("1 Personen", inPart.value());

        part.close();
        count.set(2);
        // left to the global scope, as a window does, it would still be computed
        assertEquals(0, plugin.runAll());
        assertEquals("1 Personen", inPart.value());
    }

    @Test
    void aPartOfAPlaceHasItsSourcesAndClosesWithThePlace() {
        Scope part = first.part();
        Value<Integer> length = title.map(String::length);
        part.live(length);
        assertEquals(1, titles.followers("first"));
        List<String> closed = new ArrayList<>();
        part.closeWith(() -> closed.add("follower"));

        first.close();
        assertEquals(0, titles.followers("first"));
        assertEquals(List.of("follower"), closed);
    }

    @Test
    void aPartClosedByItselfIsForgottenAndClosedOnlyOnce() {
        List<String> closed = new ArrayList<>();
        Scope part = first.part();
        part.closeWith(() -> closed.add("follower"));
        part.close();
        first.close();
        assertEquals(List.of("follower"), closed);

        Scope late = first.part(); // a part of a closed place is closed at once
        late.closeWith(() -> closed.add("late"));
        assertEquals(List.of("follower", "late"), closed);
    }

    @Test
    void aDraftHoldsBackChangesToSettingsUntilItIsCommitted() {
        Variable<Boolean> cloud = Values.setting(plugin, false);
        Variable<String> other = Values.variable(plugin, "a");
        Scope draft = first.draft();
        Value<String> shown = cloud.map(on -> on ? "Cloud" : "lokal");
        Live<String> inDraft = draft.part().live(shown); // a part of the draft, such as the content of a Dynamic
        plugin.runAll();

        draft.set(cloud, true);
        draft.set(other, "b");
        plugin.runAll();
        assertEquals("Cloud", inDraft.value()); // the draft shows its own value at once
        assertFalse(cloud.get()); // the setting waits for OK
        assertEquals("b", other.get()); // what is not a setting is changed at once

        draft.commit();
        assertTrue(cloud.get());
    }

    @Test
    void aDraftKnowsWhetherItWouldChangeASetting() {
        Variable<Integer> count = Values.setting(plugin, 3);
        Scope draft = first.draft();
        assertFalse(draft.changed());
        draft.set(count, 7);
        assertTrue(draft.changed());
        draft.set(count, 3);
        assertFalse(draft.changed(), "back to the value it has");

        draft.set(count, 7);
        draft.commit();
        assertFalse(draft.changed(), "committed, the draft and the setting agree");
        assertFalse(first.changed(), "no draft");
    }

    @Test
    void aDraftThatIsNotCommittedChangesNothing() {
        Variable<Integer> count = Values.setting(plugin, 3);
        Scope draft = first.draft();
        draft.set(count, 7);
        draft.close();

        assertEquals(3, count.get());
    }

    @Test
    void constantsAreComputedAtOnce() {
        Value<String> text = Value.of(3).map(number -> number + " Wörter");

        assertEquals("3 Wörter", first.live(text).value());
        assertEquals(0, plugin.runAll());
        assertTrue(Value.of(true).flatMap(on -> title) == title);
    }
}
