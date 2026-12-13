package at.felixb.fountainizer.core.api.types;

import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.extension.CustomLineType;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The spacing of lines of types that parser extensions add. */
class PageLayoutCustomSpacingTest {

    private static final PageLayout.Spacing INDENTED = new PageLayout.Spacing(30, 0, 0, 0, PageLayout.Alignment.LEFT);
    private static final PageLayout.Spacing RIGHT = new PageLayout.Spacing(0, 10, 0, 0, PageLayout.Alignment.RIGHT);

    /** A line that answers only its type and its custom type. */
    private static Line line(LineType type, CustomLineType custom) {
        return (Line) Proxy.newProxyInstance(Line.class.getClassLoader(), new Class<?>[] {Line.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getLineType" -> type;
                    case "getCustomType" -> Optional.ofNullable(custom);
                    default -> throw new UnsupportedOperationException(method.getName());
                });
    }

    @Test
    void aCustomLineHasTheSpacingOfTheLayoutElseOfItsTypeElseOfAction() {
        CustomLineType plain = CustomLineType.builder("radio.sound", "Sound").build();
        CustomLineType indented = CustomLineType.builder("radio.music", "Music").spacing(INDENTED).build();
        PageLayout layout = PageLayout.standard();

        assertEquals(layout.spacing(LineType.ACTION), layout.spacing(line(LineType.CUSTOM, plain)));
        assertEquals(INDENTED, layout.spacing(line(LineType.CUSTOM, indented)));
        PageLayout changed = layout.withCustomSpacing("radio.music", RIGHT);
        assertEquals(RIGHT, changed.spacing(line(LineType.CUSTOM, indented)));
        assertEquals(changed.spacing(LineType.DIALOGUE), changed.spacing(line(LineType.DIALOGUE, null)));
    }

    @Test
    void theCustomSpacingStaysWhenOtherPartsChange() {
        PageLayout layout = PageLayout.standard().withCustomSpacing("radio.music", RIGHT)
                .withPaper(PageLayout.Paper.A4)
                .withMargins(new PageLayout.Margins(1, 2, 3, 4))
                .withSpacing(LineType.ACTION, INDENTED);
        assertEquals(RIGHT, layout.customSpacings().get("radio.music"));
        assertEquals(0, PageLayout.standard().customSpacings().size());
    }
}
