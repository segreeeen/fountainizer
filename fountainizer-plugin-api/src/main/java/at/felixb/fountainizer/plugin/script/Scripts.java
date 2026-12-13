package at.felixb.fountainizer.plugin.script;

import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.plugin.Registration;
import at.felixb.fountainizer.plugin.Value;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/** The open scripts. */
public interface Scripts {

    /** All open scripts, in the order they were opened. */
    List<ScriptHandle> all();

    /** The script in front: the one selected in the window in front; empty if none is open. */
    Optional<ScriptHandle> focused();

    /**
     * The selected script, as a source for building blocks. Shown in a window, it is the script in the
     * selected tab of that window; read with {@code get()} or followed with {@code onChange} outside a window, the
     * script in front, so it also tells when another script comes to the front. With {@code flatMap} it leads to
     * values that belong to a script.
     */
    Value<Optional<ScriptHandle>> selectedScript();

    /**
     * The parser result of the selected script, as a source for building blocks. Shown in a window, it is
     * the script in the selected tab of that window; read with {@code get()}, the script in front. Empty while no
     * script is open or before it is parsed; it changes when the tab changes and when the script is parsed again.
     */
    Value<Optional<ParserResult>> selectedParserResult();

    /**
     * Opens a script that does not come from a file, in a new tab of the window in front; see
     * {@link DocumentSource}. If its script is open already, its tab comes to the front instead. Its text is loaded
     * without anything to undo.
     */
    CompletableFuture<ScriptHandle> open(DocumentSource source);

    /**
     * Asks {@code restorer} for the sources of the plugin's scripts that the editor restored from the last session,
     * at once for those open now, until the registration is closed or the plugin stops. A script it opens again
     * gets the text of the source, if that differs from the text of its last backup.
     */
    Registration restoreWith(SourceRestorer restorer);

    /** {@code listener} gets every script opened from now on. */
    Registration onOpened(Consumer<ScriptHandle> listener);

    /** {@code listener} gets every script closed from now on; it is closed already. */
    Registration onClosed(Consumer<ScriptHandle> listener);
}
