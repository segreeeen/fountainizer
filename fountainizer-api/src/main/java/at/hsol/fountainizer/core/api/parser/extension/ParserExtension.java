package at.hsol.fountainizer.core.api.parser.extension;

import java.util.Objects;

/**
 * An extension of the parser, such as one a plugin brings (plugin spec, 9 and 13.1): what it adds to the Fountain
 * syntax. It cannot be changed once built, so a parser may use it on any thread, also while parsing in the background.
 * <p>
 * Extensions run in the order of their ids, so the result is always the same (plugin spec, 9.1). Build one with
 * {@link #builder(String)}; what an extension can add comes with the next steps of the plugin framework, each as a
 * method of the builder, so code that builds one stays as it is.
 *
 * @param id who it is: lower-case letters, digits, dots and hyphens, such as the id of the plugin that brings it
 */
public record ParserExtension(String id) {

    /**
     * @throws IllegalArgumentException if {@code id} is empty or has other characters than lower-case letters,
     *                                  digits, dots and hyphens
     */
    public ParserExtension {
        Objects.requireNonNull(id);
        if (!id.matches("[a-z0-9.\\-]+")) {
            throw new IllegalArgumentException(
                    "The id of a parser extension may only have lower-case letters, digits, dots and hyphens: '"
                            + id + "'");
        }
    }

    /** Starts building an extension with {@code id}; see {@link ParserExtension#ParserExtension(String)}. */
    public static Builder builder(String id) {
        return new Builder(id);
    }

    /** Builds a {@link ParserExtension}. */
    public static final class Builder {

        private final String id;

        private Builder(String id) {
            this.id = Objects.requireNonNull(id);
        }

        /**
         * @throws IllegalArgumentException if the id is not one an extension may have
         */
        public ParserExtension build() {
            return new ParserExtension(id);
        }
    }
}
