package at.hsol.fountainizer.core.api.parser;

import java.util.Optional;

public interface StylizedTextPart {

    boolean isUnderline();

    boolean isBold();

    boolean isItalic();

    String getText();

    boolean isComment();

    /**
     * For text in markup of an extension (plugin spec, 13.4), the id of that markup; its style is already in the
     * other properties of the part. Empty for all other text.
     */
    default Optional<String> getMarkupId() {
        return Optional.empty();
    }
}
