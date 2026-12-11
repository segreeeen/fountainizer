package at.hsol.fountainizer.core.api.parser.extension;

import at.hsol.fountainizer.core.api.types.PageLayout.Spacing;

import java.util.Objects;
import java.util.Optional;

/**
 * A type of line an extension adds to Fountain (plugin spec, 9.2 and 13.2), such as the sound effects of a radio
 * play: {@code SOUND: A door creaks}. A line of it has the type {@code LineType.CUSTOM} in the result, and this type
 * in {@code Line.getCustomType()}. How it is printed is part of it; build one with {@link #builder(String, String)}.
 *
 * @param id          who it is: the id of its extension, a dot and a name, such as {@code at.example.radio.sound};
 *                    lower-case letters, digits, dots and hyphens
 * @param name        what the user sees, such as in the settings and in the search for elements
 * @param spacing     its spacing on the page, as a default the user may change; empty: as action
 * @param uppercase   whether its text is printed in capitals
 * @param bold        whether its text is printed bold
 * @param italic      whether its text is printed italic
 * @param underlined  whether its text is printed underlined
 * @param printMarker whether the marker at the start of its lines (such as {@code SOUND:}) is printed
 */
public record CustomLineType(String id, String name, Optional<Spacing> spacing, boolean uppercase, boolean bold,
                             boolean italic, boolean underlined, boolean printMarker) {

    /**
     * @throws IllegalArgumentException if {@code id} has other characters than lower-case letters, digits, dots and
     *                                  hyphens, or {@code name} is blank
     */
    public CustomLineType {
        Objects.requireNonNull(id);
        Objects.requireNonNull(name);
        Objects.requireNonNull(spacing);
        if (!id.matches("[a-z0-9.\\-]+")) {
            throw new IllegalArgumentException(
                    "The id of a line type may only have lower-case letters, digits, dots and hyphens: '" + id + "'");
        }
        if (name.isBlank()) {
            throw new IllegalArgumentException("The line type " + id + " needs a name");
        }
    }

    /**
     * Starts building a type with {@code id} and {@code name}: without a builder method, it is spaced as action,
     * printed as written, and its marker is not printed.
     */
    public static Builder builder(String id, String name) {
        return new Builder(id, name);
    }

    /** Builds a {@link CustomLineType}. */
    public static final class Builder {

        private final String id;
        private final String name;
        private Spacing spacing;
        private boolean uppercase;
        private boolean bold;
        private boolean italic;
        private boolean underlined;
        private boolean printMarker;

        private Builder(String id, String name) {
            this.id = Objects.requireNonNull(id);
            this.name = Objects.requireNonNull(name);
        }

        /** Its spacing on the page, as a default the user may change. */
        public Builder spacing(Spacing spacing) {
            this.spacing = Objects.requireNonNull(spacing);
            return this;
        }

        /** Its text is printed in capitals. */
        public Builder uppercase() {
            this.uppercase = true;
            return this;
        }

        /** Its text is printed bold. */
        public Builder bold() {
            this.bold = true;
            return this;
        }

        /** Its text is printed italic. */
        public Builder italic() {
            this.italic = true;
            return this;
        }

        /** Its text is printed underlined. */
        public Builder underlined() {
            this.underlined = true;
            return this;
        }

        /** The marker at the start of its lines (such as {@code SOUND:}) is printed. */
        public Builder printMarker() {
            this.printMarker = true;
            return this;
        }

        /**
         * @throws IllegalArgumentException as {@link CustomLineType#CustomLineType} does
         */
        public CustomLineType build() {
            return new CustomLineType(id, name, Optional.ofNullable(spacing), uppercase, bold, italic, underlined,
                    printMarker);
        }
    }
}
