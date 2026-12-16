package at.felixb.fountainizer.parser;

import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.parser.extension.CustomLineType;
import at.felixb.fountainizer.core.api.parser.extension.Match;
import at.felixb.fountainizer.core.api.parser.extension.ParserExtension;
import at.felixb.fountainizer.core.api.parser.extension.ResultEditor;
import at.felixb.fountainizer.core.api.parser.extension.ResultProcessor;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.parser.extension.Extensions;
import at.felixb.fountainizer.parser.extension.ParserExtensionException;

import java.util.Collections;
import java.util.EnumSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Runs the result processors of the extensions on the finished result, in the order of
 * the extensions' ids, each with an editor of its own that knows its types and its id.
 */
final class ResultProcessing {

    /** Lines whose text a processor may not change: other parts of the result hold it, or it has no text. */
    private static final Set<LineType> FIXED_TEXT = EnumSet.of(LineType.CHARACTER, LineType.HEADING, LineType.EMPTY,
            LineType.COMMENT, LineType.PAGEBREAK);

    private ResultProcessing() {
    }

    /**
     * Runs the processors of {@code extensions}, which are in the order of their ids, on {@code result}; they see it
     * as {@code shown}, which has the same content.
     *
     * @throws ParserExtensionException if a processor throws, or makes a change its editor refuses
     */
    static void run(List<ParserExtension> extensions, ParserObject result, ParserResult shown) {
        if (extensions.stream().allMatch(extension -> extension.resultProcessors().isEmpty())) {
            return;
        }
        Set<Line> lines = Collections.newSetFromMap(new IdentityHashMap<>());
        for (int i = 0; i < result.content().getLineCount(); i++) {
            lines.add(result.content().get(i));
        }
        result.content().getTitlepageLines().values().forEach(lines::addAll);
        result.content().getCustomTitlePageFields().values().forEach(lines::addAll);

        for (ParserExtension extension : extensions) {
            Editor editor = new Editor(extension, result, lines);
            for (ResultProcessor processor : extension.resultProcessors()) {
                try {
                    processor.process(shown, editor);
                } catch (ParserExtensionException e) {
                    throw e;
                } catch (RuntimeException e) {
                    throw new ParserExtensionException(extension.id(), "a result processor failed: " + e, e);
                }
            }
        }
    }

    /** The changes one extension may make. */
    private record Editor(ParserExtension extension, ParserObject result, Set<Line> lines) implements ResultEditor {

        @Override
        public void retype(Line line, CustomLineType type, int markerLength) {
            ParserLine own = own(line);
            Match match = Extensions.match(type, markerLength);
            if (own.getLineType() != LineType.ACTION && own.getLineType() != LineType.CUSTOM) {
                throw new IllegalArgumentException("Only lines of action or of a type of an extension can get a type "
                        + "of an extension, not one of " + own.getLineType() + ": '" + own.getText() + "'");
            }
            if (!Extensions.hasLineType(extension, match.type())) {
                throw new IllegalArgumentException("The line type " + match.type().id() + " is not one of the "
                        + "extension");
            }
            String written = own.getTextAsWritten() != null ? own.getTextAsWritten() : own.getText();
            if (match.markerLength() > written.length()) {
                throw new IllegalArgumentException("The marker is longer than the line: " + match.markerLength()
                        + " in '" + written + "'");
            }
            result.metaData().forgetLine(own);
            own.setLineType(LineType.CUSTOM);
            own.setCustomType(match.type());
            own.setTextAsWritten(written);
            own.setText(Formatter.formatCustom(written, match));
            result.metaData().considerLine(own);
        }

        @Override
        public void retypeAsAction(Line line) {
            ParserLine own = own(line);
            if (own.getLineType() != LineType.CUSTOM) {
                throw new IllegalArgumentException("Only lines of a type of an extension can become action again, "
                        + "not one of " + own.getLineType() + ": '" + own.getText() + "'");
            }
            result.metaData().forgetLine(own);
            own.setLineType(LineType.ACTION);
            own.setCustomType(null);
            if (own.getTextAsWritten() != null) {
                own.setText(Formatter.format(own.getTextAsWritten(), LineType.ACTION));
                own.setTextAsWritten(null);
            }
            result.metaData().considerLine(own);
        }

        @Override
        public void setText(Line line, String text) {
            ParserLine own = own(line);
            Objects.requireNonNull(text);
            if (FIXED_TEXT.contains(own.getLineType())) {
                throw new IllegalArgumentException("The text of a line of " + own.getLineType()
                        + " cannot be changed: '" + own.getText() + "'");
            }
            own.setText(text);
        }

        @Override
        public void putExtra(String key, Object value) {
            Objects.requireNonNull(key);
            if (!key.startsWith(extension.id() + ".") || key.length() == extension.id().length() + 1) {
                throw new IllegalArgumentException("The key of an extra has to start with the id of its extension "
                        + "and a dot: " + extension.id() + ".");
            }
            result.metaData().putExtra(key, value);
        }

        /** {@code line} as a line of this result. */
        private ParserLine own(Line line) {
            Objects.requireNonNull(line);
            if (!lines.contains(line)) {
                throw new IllegalArgumentException("The line is not one of this result: '" + line.getText() + "'");
            }
            return (ParserLine) line;
        }
    }
}
