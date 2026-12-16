package at.felixb.fountainizer.parser.extension;

import at.felixb.fountainizer.core.api.parser.extension.CustomLineType;
import at.felixb.fountainizer.core.api.types.PageLayout.Spacing;

import java.util.Objects;
import java.util.Optional;

/**
 * Builds a {@link CustomLineType}: without a builder method, it is spaced as action, printed as written, and its
 * marker is not printed.
 */
public final class CustomLineTypeBuilder {

    private record Type(String id, String name, Optional<Spacing> spacing, boolean uppercase, boolean bold,
                        boolean italic, boolean underlined, boolean printMarker) implements CustomLineType {
    }

    private final String id;
    private final String name;
    private Spacing spacing;
    private boolean uppercase;
    private boolean bold;
    private boolean italic;
    private boolean underlined;
    private boolean printMarker;

    private CustomLineTypeBuilder(String id, String name) {
        this.id = Objects.requireNonNull(id);
        this.name = Objects.requireNonNull(name);
    }

    /** Starts building a type with {@code id} and {@code name}. */
    public static CustomLineTypeBuilder lineType(String id, String name) {
        return new CustomLineTypeBuilder(id, name);
    }

    /** Its spacing on the page, as a default the user may change. */
    public CustomLineTypeBuilder spacing(Spacing spacing) {
        this.spacing = Objects.requireNonNull(spacing);
        return this;
    }

    /** Its text is printed in capitals. */
    public CustomLineTypeBuilder uppercase() {
        this.uppercase = true;
        return this;
    }

    /** Its text is printed bold. */
    public CustomLineTypeBuilder bold() {
        this.bold = true;
        return this;
    }

    /** Its text is printed italic. */
    public CustomLineTypeBuilder italic() {
        this.italic = true;
        return this;
    }

    /** Its text is printed underlined. */
    public CustomLineTypeBuilder underlined() {
        this.underlined = true;
        return this;
    }

    /** The marker at the start of its lines (such as {@code SOUND:}) is printed. */
    public CustomLineTypeBuilder printMarker() {
        this.printMarker = true;
        return this;
    }

    /**
     * @throws IllegalArgumentException as {@link Extensions#checkLineType} does
     */
    public CustomLineType build() {
        CustomLineType type = new Type(id, name, Optional.ofNullable(spacing), uppercase, bold, italic, underlined,
                printMarker);
        Extensions.checkLineType(type);
        return type;
    }
}
