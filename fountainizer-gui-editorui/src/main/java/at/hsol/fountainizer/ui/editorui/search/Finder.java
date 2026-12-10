package at.hsol.fountainizer.ui.editorui.search;

import at.hsol.fountainizer.ui.editorui.common.MessageKey;
import at.hsol.fountainizer.ui.editorui.common.Messages;
import at.hsol.fountainizer.ui.editorui.editor.ScriptEditor;
import at.hsol.fountainizer.ui.editorui.script.ScriptDocument;
import at.hsol.fountainizer.ui.editorui.text.TextSearch;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * Searching in the script in front, for the search bar (spec, 4.32) and the dialog Suchen/Ersetzen (4.30): finds the
 * places, marks them in the editor, the current one selected, and goes from one to the next. Follows the tab in
 * front and finds the places again whenever its text has been parsed anew.
 */
final class Finder {

    private final Supplier<TextSearch.Query> query;
    private final BooleanSupplier active;
    private final Runnable changed;
    /** Documents that tell this finder when they are parsed anew; each is asked only once. */
    private final Set<ScriptDocument> following = Collections.newSetFromMap(new WeakHashMap<>());
    private ScriptDocument document;
    private List<TextSearch.Match> matches = List.of();
    private int current = -1;

    /**
     * @param query   what is searched for now
     * @param active  whether the search is open: only then are places marked
     * @param changed runs whenever the places or the current one changed, for showing where it is
     */
    Finder(Supplier<TextSearch.Query> query, BooleanSupplier active, Runnable changed) {
        this.query = query;
        this.active = active;
        this.changed = changed;
    }

    /** Searches in {@code shown} from now on, the script in front; the marks go from the one before. */
    void follow(ScriptDocument shown) {
        if (shown == document) {
            return;
        }
        clearMarks();
        document = shown;
        if (document != null && following.add(document)) {
            ScriptDocument added = document;
            added.onParsed(() -> {
                if (added == document && active.getAsBoolean()) {
                    search(false); // written on, or the element of a line has become known
                }
            });
        }
        if (active.getAsBoolean()) {
            search(false); // marks; the cursor stays where it is in the script now in front
        }
    }

    ScriptDocument document() {
        return document;
    }

    /**
     * Finds all places again. {@code jump}: the first place from the start of the selection becomes the current one
     * and is selected (the search changed); else the current one is the place that is selected, if any (the text
     * changed).
     */
    void search(boolean jump) {
        if (document == null || !active.getAsBoolean()) {
            matches = List.of();
            current = -1;
            changed.run();
            return;
        }
        ScriptEditor editor = document.editor();
        matches = TextSearch.find(editor.getText(), query.get(), document.lineTypes());
        if (jump) {
            current = TextSearch.nextFrom(matches, editor.selectionStart());
            if (current >= 0) {
                editor.select(matches.get(current).start(), matches.get(current).end());
            }
        } else {
            current = matches.indexOf(new TextSearch.Match(editor.selectionStart(), editor.selectionEnd()));
        }
        document.editor().showMatches(matches, current);
        changed.run();
    }

    /** To the next place ({@code forward}) or the one before, from the current one or else from the cursor. */
    void step(boolean forward) {
        if (document == null || matches.isEmpty()) {
            return;
        }
        ScriptEditor editor = document.editor();
        if (current >= 0) {
            current = Math.floorMod(current + (forward ? 1 : -1), matches.size());
        } else {
            current = forward ? TextSearch.nextFrom(matches, editor.selectionEnd())
                    : TextSearch.previousFrom(matches, editor.selectionStart());
        }
        editor.select(matches.get(current).start(), matches.get(current).end());
        editor.showMatches(matches, current);
        changed.run();
    }

    /** Replaces the current place and goes to the next one; without a current place, goes to the next one. */
    void replaceCurrent(String replacement) {
        if (document == null || current < 0) {
            step(true);
            return;
        }
        ScriptEditor editor = document.editor();
        TextSearch.Match match = matches.get(current);
        editor.replace(match.start(), match.end(), replacement, false);
        int after = match.start() + replacement.length();
        editor.select(after, after);
        search(true);
    }

    /** Replaces every place found, as one change that can be undone; gives how many. */
    int replaceAll(String replacement) {
        if (document == null || matches.isEmpty()) {
            return 0;
        }
        int count = matches.size();
        document.editor().replaceAll(matches, replacement);
        search(false);
        return count;
    }

    /** Takes the marks away; the selection stays. */
    void clearMarks() {
        if (document != null) {
            document.editor().showMatches(List.of(), -1);
        }
        matches = List.of();
        current = -1;
    }

    /** "3 von 293", "Nicht gefunden", "293 Treffer" (none current) or nothing for an empty search. */
    String status() {
        if (query.get().text().isEmpty()) {
            return "";
        }
        if (matches.isEmpty()) {
            return Messages.get(MessageKey.FIND_NONE);
        }
        return current < 0 ? Messages.get(MessageKey.FIND_COUNT, matches.size())
                : Messages.get(MessageKey.FIND_POSITION, current + 1, matches.size());
    }

    /** Whether something is searched for and nothing is found. */
    boolean nothingFound() {
        return !query.get().text().isEmpty() && matches.isEmpty();
    }

    /** The text selected in {@code shown}, to search for it: only within one line; none without a script. */
    static Optional<String> selectionToSearch(ScriptDocument shown) {
        return Optional.ofNullable(shown).map(document -> document.editor().selectedText())
                .filter(selected -> !selected.isEmpty() && !selected.contains("\n"));
    }
}
