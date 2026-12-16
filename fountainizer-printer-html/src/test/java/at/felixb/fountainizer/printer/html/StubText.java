package at.felixb.fountainizer.printer.html;

import at.felixb.fountainizer.core.api.parser.StylizedText;
import at.felixb.fountainizer.core.api.parser.StylizedTextPart;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/** Text for test lines, made of parts with emphasis; {@link #plain(String)} for text without emphasis. */
record StubText(List<Part> getStylizedTextParts) implements StylizedText {

    record Part(String getText, boolean isBold, boolean isItalic, boolean isUnderline, boolean isComment)
            implements StylizedTextPart {
                @Override public Optional<String> getMarkupId() { return Optional.empty(); }
    }

    static StubText plain(String text) {
        return of(new Part(text, false, false, false, false));
    }

    static StubText of(Part... parts) {
        return new StubText(Arrays.asList(parts));
    }

    @Override
    public StylizedText substring(int beginIndex, int endIndex) {
        throw new UnsupportedOperationException("not needed by the HTML printer");
    }

    @Override
    public void convertToUpperCase() {
        throw new UnsupportedOperationException("not needed by the HTML printer");
    }

    @Override
    public String getRawText() {
        return getStylizedTextParts.stream().map(Part::getText).collect(Collectors.joining());
    }
}
