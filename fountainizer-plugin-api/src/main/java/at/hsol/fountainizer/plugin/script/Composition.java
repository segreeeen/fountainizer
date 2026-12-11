package at.hsol.fountainizer.plugin.script;

import at.hsol.fountainizer.plugin.Registration;

import java.util.concurrent.CompletableFuture;

/**
 * Provisional text (spec 8.4), such as what speech recognition guesses before a sentence is done; made with
 * {@link ScriptHandle#compose()}:
 * <pre>{@code
 * Composition c = script.compose();   // at the cursor; replaces the selection only when taken over
 * c.update("Anna geht zur");          // provisional: shown differently, not part of the text
 * c.update("Anna geht zur Tür");
 * c.commit("Anna geht zur Tür.");     // one step for undo, origin PLUGIN
 * }</pre>
 * Provisional text is shown at its place, underlined and dimmed, but it is not parsed, saved, backed up, found or
 * undone, and no change is told for it. Its place moves with the text. There is at most one per script.
 * <p>
 * It is cancelled by {@link #cancel()}, by another {@code compose()} on the script, when the script is closed, and
 * when the user selects other text or clicks into it; {@link #onCancelled} tells it. Calls after it ended do nothing.
 */
public interface Composition {

    /** Shows {@code text} as the guess so far, in place of the one before. */
    void update(String text);

    /**
     * Takes over {@code text} in place of the provisional text and of the selection it was started on, as one step
     * for undo, and ends. False if it had ended, or the script can only be read.
     */
    CompletableFuture<Boolean> commit(String text);

    /** Ends it without changing the text. */
    void cancel();

    /** {@code listener} runs on the plugin's thread when it is cancelled, for whatever reason; not when taken over. */
    Registration onCancelled(Runnable listener);

    /** Whether it is still shown: not taken over and not cancelled. */
    boolean isActive();
}
