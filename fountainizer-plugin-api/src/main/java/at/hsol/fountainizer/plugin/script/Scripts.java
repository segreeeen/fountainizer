package at.hsol.fountainizer.plugin.script;

import at.hsol.fountainizer.core.api.parser.ParserResult;
import at.hsol.fountainizer.plugin.Value;

import java.util.Optional;

/** The open scripts (spec 8.1). */
public interface Scripts {

    /**
     * The parser result of the selected script, as a source for building blocks (spec 6.4). Shown in a window, it is
     * the script in the selected tab of that window; read with {@code get()}, the script in front. Empty while no
     * script is open or before it is parsed; it changes when the tab changes and when the script is parsed again.
     */
    Value<Optional<ParserResult>> selectedParserResult();
}
