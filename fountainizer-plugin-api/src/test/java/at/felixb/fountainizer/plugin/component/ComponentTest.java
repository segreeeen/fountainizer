package at.felixb.fountainizer.plugin.component;

import at.felixb.fountainizer.plugin.Value;
import at.felixb.fountainizer.plugin.action.Action;
import at.felixb.fountainizer.plugin.internal.Shaped;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ComponentTest {

    @Test
    void whatEveryComponentCanHaveIsCollectedInOneShape() {
        Value<Boolean> visible = Value.of(false);
        Value<Boolean> enabled = Value.of(true);
        Text text = Text.of("Hallo");

        Shaped shaped = (Shaped) text.grow().visibleWhen(visible).enabledWhen(enabled);

        assertSame(text, shaped.component());
        assertTrue(shaped.grows());
        assertSame(visible, shaped.visible());
        assertSame(enabled, shaped.enabled());
    }

    @Test
    void copiesWithAChangeLeaveTheOriginalAsItWas() {
        Column column = Column.of(Text.of("a"), Text.of("b"));
        Column wide = column.withGap(Gap.LARGE).withPadding(Gap.MEDIUM).withAlign(Align.END);

        assertEquals(Gap.SMALL, column.gap());
        assertEquals(Gap.NONE, column.padding());
        assertEquals(Align.START, column.align());
        assertEquals(Gap.LARGE, wide.gap());
        assertEquals(Gap.MEDIUM, wide.padding());
        assertEquals(Align.END, wide.align());
        assertEquals(2, wide.children().size());
        assertEquals(Align.CENTER, Row.of().align());
    }

    @Test
    void wrongDescriptionsAreRefusedWhenTheyAreMade() {
        assertThrows(IllegalArgumentException.class, () -> Grid.of(0));
        assertThrows(IllegalArgumentException.class, () -> Split.sideBySide(Text.of("a"), Text.of("b"))
                .withPosition(1.5));
        assertThrows(IllegalArgumentException.class, () -> NumberField.of(null, 3, 1));
        assertThrows(NullPointerException.class, () -> NumberField.of(null, 1, 3));
        assertThrows(IllegalArgumentException.class, () -> Tabs.of());
        assertThrows(NullPointerException.class, () -> Column.of(Text.of("a"), null));
        assertThrows(IllegalArgumentException.class, () -> Link.of("x", URI.create("file:///etc/passwd")));
        assertThrows(IllegalArgumentException.class, () -> Item.of("x").withLine(-1));
        assertThrows(IllegalArgumentException.class, () -> Color.hex("red"));
        assertThrows(IllegalArgumentException.class, () -> Color.rgb(0, 256, 0));
    }

    @Test
    void colorsAreOfThePaletteOrFixed() {
        assertEquals("accent", Color.ACCENT.paletteRole().orElseThrow());
        assertFalse(Color.hex("#3A7BD5").paletteRole().isPresent());
        assertEquals("#3a7bd5", Color.hex("#3A7BD5").toString());
        assertEquals(Color.rgb(58, 123, 213), Color.hex("#3a7bd5"));
    }

    @Test
    void aButtonRunsOnlyAnActionThatRuns() {
        Action runs = Action.builder("runs").setName("Läuft").onRun(context -> { }).build();
        Action held = Action.builder("held").setName("Halten").onPress(context -> { }).build();

        assertEquals("Läuft", Button.of(runs).text());
        assertThrows(IllegalArgumentException.class, () -> Button.of(held));
        assertThrows(IllegalArgumentException.class, () -> ItemList.of(List.of()).withItemActions(held));
    }

    @Test
    void anItemGoesToALineOrCallsCodeButNotBoth() {
        Item jumping = Item.of("Szene").withOnSelect(() -> { }).withLine(4);
        Item calling = Item.of("Szene").withLine(4).withOnSelect(() -> { });

        assertEquals(4, jumping.line().orElseThrow());
        assertTrue(jumping.onSelect().isEmpty());
        assertTrue(calling.line().isEmpty());
        assertTrue(calling.onSelect().isPresent());
    }

    @Test
    void theTextsOfATableAreComputedOnceForEachRowAndColumn() {
        Table<Integer> table = Table.of(List.of(3, 12))
                .withColumn("Zahl", number -> Integer.toString(number))
                .withColumn("Doppelt", number -> Integer.toString(number * 2));

        List<Table.Row<Integer>> rows = table.rows().get();
        assertEquals(List.of("Zahl", "Doppelt"), table.headings());
        assertEquals(List.of("3", "6"), rows.get(0).cells());
        assertEquals(12, rows.get(1).item());
        assertEquals(List.of("12", "24"), rows.get(1).cells());
    }

    @Test
    void aDynamicPartIsBuiltFromItsValue() {
        Dynamic dynamic = Dynamic.of(Value.of(2), count -> Column.of(Text.of("1"), Text.of("2")).withGap(Gap.NONE));

        assertEquals(2, ((Column) dynamic.content().get()).children().size());
    }

    @Test
    void aPictureKeepsItsOwnCopy() {
        byte[] data = {1, 2, 3};
        Image image = Image.of(data);
        data[0] = 9;
        image.data()[1] = 9;

        assertEquals(1, image.data()[0]);
        assertEquals(2, image.data()[1]);
    }
}
