package at.felixb.fountainizer.plugin.component;

import at.felixb.fountainizer.plugin.Value;
import at.felixb.fountainizer.plugin.internal.Shaped;
import at.felixb.fountainizer.plugin.internal.Slotted;
import at.felixb.fountainizer.plugin.ui.Icon;

/**
 * A part of the window that a plugin describes with building blocks, such as a column with a heading and
 * a list. The editor builds it, draws it in its own look (palette, font, zoom) and keeps it up to date; the plugin
 * writes no JavaFX code. Components are descriptions that never change: they can be kept, reused and put together
 * with ordinary Java methods.
 *
 * <pre>{@code
 * Component participant(Person person) {
 *     return Row.of(Dot.of(person.color()), Text.of(person.name()), Text.dimmed(person.status()));
 * }
 * }</pre>
 *
 * A plugin cannot implement this interface itself; the building blocks are the classes of this package and
 * {@link Icon}.
 */
public sealed interface Component
        permits Column, Row, Grid, Scroll, Tabs, Section, Split,
        Text, Icon, Dot, Image, Level, Progress, Separator, Link,
        Button, Toggle, Checkbox, TextField, TextArea, NumberField, Slider, ChoiceField, FileField, FolderField,
        SecretField, Form,
        ItemList, Table, Canvas, Web, Dynamic, Shaped, Slotted {

    /**
     * This component, taking the space that is left in a {@link Column} (its height), a {@link Row} or a
     * {@link Grid} (its width). Without this a component takes the space it needs.
     */
    default Component grow() {
        return Shaped.of(this).grow();
    }

    /**
     * This component, shown only while {@code visible} is true; hidden, it leaves no gap. For example a field that
     * only matters while a setting is on.
     */
    default Component visibleWhen(Value<Boolean> visible) {
        return Shaped.of(this).visibleWhen(visible);
    }

    /**
     * This component, usable only while {@code enabled} is true; otherwise it is shown greyed out. In a component
     * that holds others, this goes for all of them.
     */
    default Component enabledWhen(Value<Boolean> enabled) {
        return Shaped.of(this).enabledWhen(enabled);
    }
}
