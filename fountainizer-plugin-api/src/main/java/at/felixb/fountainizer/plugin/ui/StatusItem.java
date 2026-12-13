package at.felixb.fountainizer.plugin.ui;

import at.felixb.fountainizer.plugin.Value;

import java.util.Objects;

/**
 * Something small at the right of the bar under the editor, such as "1234 words". Build one with
 * {@link #builder} and add it with {@code Ui.addStatusItem}.
 * <p>
 * A status item only shows values; where they come from is up to the plugin. A text that depends on the script, for
 * example, is computed from {@code Scripts.selectedParserResult()} with {@code Value.map}. The editor shows the item
 * under every editor, follows the values, and leaves out the item, gap included, while it is hidden.
 */
public final class StatusItem {

    private final String id;
    private final Value<String> text;
    private final Value<Boolean> visible;

    private StatusItem(Builder builder) {
        id = builder.id;
        text = builder.text;
        visible = builder.visible;
    }

    /** Starts a status item with {@code id}, unique among the status items of the plugin. */
    public static Builder builder(String id) {
        return new Builder(id);
    }

    /** Unique among the status items of the plugin. */
    public String id() {
        return id;
    }

    /** The text it shows. */
    public Value<String> text() {
        return text;
    }

    /** Whether it is shown; null counts as hidden. */
    public Value<Boolean> visible() {
        return visible;
    }

    /** Builds a {@link StatusItem}; a text is required. */
    public static final class Builder {

        private final String id;
        private Value<String> text;
        private Value<Boolean> visible = Value.of(true);

        private Builder(String id) {
            this.id = Objects.requireNonNull(id);
        }

        /** Shows {@code text} and follows it when it changes. Required. */
        public Builder showText(Value<String> text) {
            this.text = Objects.requireNonNull(text);
            return this;
        }

        /**
         * Shows the item only while {@code visible} is true, for example a setting the user can switch off. Without
         * this the item is always visible.
         */
        public Builder visibleWhen(Value<Boolean> visible) {
            this.visible = Objects.requireNonNull(visible);
            return this;
        }

        /** @throws IllegalStateException if the item shows nothing */
        public StatusItem build() {
            if (text == null) {
                throw new IllegalStateException("The status item " + id + " shows nothing: give it a text");
            }
            return new StatusItem(this);
        }
    }
}
