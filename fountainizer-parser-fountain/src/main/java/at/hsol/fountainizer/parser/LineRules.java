package at.hsol.fountainizer.parser;

import at.hsol.fountainizer.core.api.parser.extension.LineContext;
import at.hsol.fountainizer.core.api.parser.extension.LineRule;
import at.hsol.fountainizer.core.api.parser.extension.Match;
import at.hsol.fountainizer.core.api.parser.extension.ParserExtension;
import at.hsol.fountainizer.core.api.parser.extension.ParserExtensionException;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * The line rules of the parser's extensions (plugin spec, 9.2 and 13.2), in the order they are asked: by the ids of
 * their extensions (9.1), and within an extension in the order they were added. The first rule that matches wins.
 */
final class LineRules {

    /** A rule and the extension it belongs to, which tells what types it may give, and whom to blame. */
    private record Entry(ParserExtension extension, LineRule rule) {
    }

    private final List<Entry> beforeBuiltin = new ArrayList<>();
    private final List<Entry> insteadOfAction = new ArrayList<>();

    LineRules(List<ParserExtension> extensions) {
        extensions.stream().sorted(Comparator.comparing(ParserExtension::id)).forEach(extension -> {
            for (ParserExtension.Rule rule : extension.lineRules()) {
                Entry entry = new Entry(extension, rule.rule());
                switch (rule.place()) {
                    case BEFORE_BUILTIN -> beforeBuiltin.add(entry);
                    case INSTEAD_OF_ACTION -> insteadOfAction.add(entry);
                }
            }
        });
    }

    /**
     * What the first rule at {@code place} that matches {@code line} found; nothing if none does. A rule that gives a
     * type its extension does not have counts as not matching.
     *
     * @throws ParserExtensionException if a rule throws, gives null, or a marker longer than the line
     */
    Optional<Match> test(LineRule.Place place, ParserLine line) {
        List<Entry> entries = place == LineRule.Place.BEFORE_BUILTIN ? beforeBuiltin : insteadOfAction;
        if (entries.isEmpty()) {
            return Optional.empty();
        }
        LineContext context = context(line);
        for (Entry entry : entries) {
            Optional<Match> match = ask(entry, context);
            if (match.isPresent() && entry.extension().hasLineType(match.get().type())) {
                if (match.get().markerLength() > context.text().length()) {
                    throw new ParserExtensionException(entry.extension().id(), "the marker of a line is longer than "
                            + "the line: " + match.get().markerLength() + " in '" + context.text() + "'", null);
                }
                return match;
            }
        }
        return Optional.empty();
    }

    private static Optional<Match> ask(Entry entry, LineContext context) {
        Optional<Match> match;
        try {
            match = entry.rule().test(context);
        } catch (RuntimeException e) {
            throw new ParserExtensionException(entry.extension().id(), "a line rule threw " + e, e);
        }
        if (match == null) {
            throw new ParserExtensionException(entry.extension().id(), "a line rule gave null", null);
        }
        return match;
    }

    /** What a rule sees of {@code line}; lines that contain only comments are skipped. */
    private static LineContext context(ParserLine line) {
        ParserLine previous = line.prevSkippingComments();
        ParserLine next = line.nextSkippingComments();
        return new LineContext(textOf(line),
                previous == null ? Optional.empty() : Optional.ofNullable(previous.getLineType()),
                textOf(previous), textOf(next), line.hasEmptyLineBefore(), line.hasEmptyLineAfter());
    }

    private static String textOf(ParserLine line) {
        return line == null || line.getText() == null ? "" : line.getText();
    }
}
